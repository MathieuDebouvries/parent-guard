package com.parentguard.app.child

import android.content.Context
import android.provider.ContactsContract
import com.parentguard.app.firebase.Contact

/**
 * Lit les contacts du téléphone de l'enfant via ContentResolver.
 * Nécessite la permission READ_CONTACTS (demandée dans le parcours enfant).
 * Dédoublonne par numéro normalisé et garde le format d'affichage d'origine.
 */
object ContactsReader {

    fun read(context: Context): List<Contact> {
        val byNumber = LinkedHashMap<String, Contact>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE LOCALIZED ASC",
        )?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext()) {
                val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                val rawNumber = if (numIdx >= 0) cursor.getString(numIdx)?.trim().orEmpty() else ""
                if (rawNumber.isBlank()) continue
                val key = rawNumber.filter { it.isDigit() || it == '+' }
                if (key.isBlank()) continue
                byNumber.putIfAbsent(key, Contact(name.ifBlank { rawNumber }, rawNumber))
            }
        }
        return byNumber.values.toList()
    }
}
