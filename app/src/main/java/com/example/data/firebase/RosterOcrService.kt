package com.example.data.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.data.model.OcrExtractedShift
import com.example.data.model.OcrScanResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "RosterOcrService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class RosterOcrService {

    private val rosterResponseSchema = Schema.obj(
        properties = mapOf(
            "matchedWorkerName" to Schema.string(
                description = "Exact worker name matched on the roster, or empty string if not found"
            ),
            "summaryNote" to Schema.string(
                description = "Brief Portuguese note explaining what was found or why shifts were empty"
            ),
            "shifts" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "dateIso" to Schema.string(
                            description = "Shift date in YYYY-MM-DD format"
                        ),
                        "dayLabel" to Schema.string(
                            description = "Day label as shown on the roster, e.g. Mon 07 Dec"
                        ),
                        "startTime" to Schema.string(
                            description = "Shift start time in 24h HH:mm format"
                        ),
                        "endTime" to Schema.string(
                            description = "Shift end time in 24h HH:mm format"
                        ),
                        "breakMinutes" to Schema.integer(
                            description = "Break duration in minutes if listed, otherwise default"
                        ),
                        "notes" to Schema.string(
                            description = "Station, role, or section note if visible on the roster"
                        )
                    ),
                    optionalProperties = listOf("notes")
                ),
                description = "List of shifts assigned strictly to the requested worker"
            )
        )
    )

    private fun rosterGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = rosterResponseSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = rosterGenerationConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = rosterGenerationConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary OCR model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary OCR model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap =
        withContext(Dispatchers.IO) {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Não foi possível abrir a imagem selecionada.")
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)

            val maxDimension = 2048
            val largest = max(boundsOpts.outWidth, boundsOpts.outHeight)
            var sampleSize = 1
            while (largest / sampleSize > maxDimension) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: throw IllegalStateException("Formato de imagem inválido.")

            val maxSide = max(decoded.width, decoded.height)
            if (maxSide > maxDimension) {
                val scale = maxDimension.toFloat() / maxSide.toFloat()
                val targetW = (decoded.width * scale).roundToInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            } else {
                decoded
            }
        }

    suspend fun scanRosterBitmap(
        bitmap: Bitmap,
        workerName: String,
        referenceYearMonth: String,
        defaultBreakMinutes: Int
    ): OcrScanResult {
        val cleanName = workerName.trim()
        require(cleanName.isNotEmpty()) { "Configure seu nome antes de escanear a escala." }

        val promptText = """
            Você é um especialista em leitura de escalas (rosters) de restaurantes e bares na Irlanda e Europa.
            Analise cuidadosamente a foto da escala enviada e encontre EXCLUSIVAMENTE os turnos pertencentes ao funcionário cujo nome é:
            "$cleanName"

            Regras rigorosas:
            1. Procure correspondência exata ou aproximada para "$cleanName" (ignorando maiúsculas/minúsculas, acentos, ou usando primeiro nome + inicial/sobrenome se o nome completo aparecer abreviado na tabela).
            2. IGNORE completamente turnos de outros funcionários.
            3. IGNORE dias marcados como "OFF", "DAY OFF", "HOL", "H", "SICK", "X" ou células vazias.
            4. Converta os horários para formato 24h "HH:mm" (ex: "9am - 5:30pm" -> startTime "09:00", endTime "17:30"; "17-close" ou "17:00-23:00" -> estime ou use o horário final visível; "12.00 - 20.00" -> "12:00", "20:00").
            5. Para "dateIso", use o formato "YYYY-MM-DD". Se o ano ou mês não estiver escrito na folha, use o mês de referência "$referenceYearMonth" e alinhe com o dia do mês/semana mostrado no cabeçalho da tabela.
            6. Se houver pausa explícita na célula ou coluna (ex: "30m break"), informe em "breakMinutes"; caso contrário use $defaultBreakMinutes.
            7. Se o nome "$cleanName" NÃO aparecer na escala, retorne "shifts" vazio e explique em "summaryNote" em português.
        """.trimIndent()

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            val input = content {
                image(bitmap)
                text(promptText)
            }
            model.generateContentStream(input).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("O reconhecimento da escala retornou uma resposta vazia.")
        }

        val root = JSONObject(jsonText)
        val matchedName = root.optString("matchedWorkerName", cleanName).ifBlank { cleanName }
        val summaryNote = root.optString("summaryNote", "")
        val shiftsArray = root.optJSONArray("shifts")
        val extracted = mutableListOf<OcrExtractedShift>()

        if (shiftsArray != null) {
            for (i in 0 until shiftsArray.length()) {
                val obj = shiftsArray.optJSONObject(i) ?: continue
                val dateIso = normalizeDateIso(obj.optString("dateIso", ""), referenceYearMonth)
                val startTime = normalizeTime(obj.optString("startTime", ""))
                val endTime = normalizeTime(obj.optString("endTime", ""))
                if (dateIso.isBlank() || startTime.isBlank() || endTime.isBlank()) continue

                extracted.add(
                    OcrExtractedShift(
                        tempId = UUID.randomUUID().toString(),
                        dateIso = dateIso,
                        dayLabel = obj.optString("dayLabel", dateIso),
                        startTime = startTime,
                        endTime = endTime,
                        breakMinutes = obj.optInt("breakMinutes", defaultBreakMinutes).coerceIn(0, 480),
                        matchedName = matchedName,
                        notes = obj.optString("notes", "").take(300),
                        selected = true
                    )
                )
            }
        }

        return OcrScanResult(
            workerQuery = cleanName,
            summaryNote = summaryNote,
            shifts = extracted.sortedBy { it.dateIso }
        )
    }

    private fun normalizeDateIso(raw: String, fallbackYearMonth: String): String {
        val trimmed = raw.trim()
        if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(trimmed)) return trimmed
        val dayMatch = Regex("(\\d{1,2})").find(trimmed)?.groupValues?.get(1)?.toIntOrNull()
        if (dayMatch != null && dayMatch in 1..31 && Regex("^\\d{4}-\\d{2}$").matches(fallbackYearMonth)) {
            return String.format("%s-%02d", fallbackYearMonth, dayMatch)
        }
        return ""
    }

    private fun normalizeTime(raw: String): String {
        val match = Regex("(\\d{1,2})[:.hH](\\d{2})").find(raw.trim())
        if (match != null) {
            val h = match.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: return ""
            val m = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: return ""
            return String.format("%02d:%02d", h, m)
        }
        return ""
    }
}
