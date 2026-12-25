package com.example.data.firebase

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

private val EMAIL_REGEX = Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}")

private fun sanitizeErrorMessage(raw: String): String =
    EMAIL_REGEX.replace(raw, "[redacted]")

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val code = (rootError as? FirebaseFirestoreException)?.code?.name ?: rootError.javaClass.simpleName
    val safeMessage = sanitizeErrorMessage(rootError.message ?: code)

    val errorInfoJson = JSONObject().apply {
        put("code", code)
        put("error", safeMessage)
        put("operationType", operationType.value)
        put("path", path ?: "")
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", jsonString)
    return jsonString
}
