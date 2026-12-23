package com.hundun.server.android.files

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FileChooserMimePolicyTest {
    @Test
    fun mapsImageAcceptList() {
        assertArrayEquals(
            arrayOf("image/jpeg", "image/png", "image/webp"),
            FileChooserMimePolicy.mimeTypesForAccept(
                arrayOf("image/jpeg", "image/png", "image/webp"),
            ),
        )
        assertArrayEquals(
            arrayOf("image/jpeg", "image/png"),
            FileChooserMimePolicy.mimeTypesForAccept(arrayOf("image/jpeg, .png")),
        )
        assertArrayEquals(
            arrayOf("image/*"),
            FileChooserMimePolicy.mimeTypesForAccept(arrayOf("image/*")),
        )
    }

    @Test
    fun mapsHtmlExtensions() {
        assertArrayEquals(
            arrayOf("text/html"),
            FileChooserMimePolicy.mimeTypesForAccept(arrayOf(".html,.htm")),
        )
    }

    @Test
    fun fallsBackToAllTypesWhenFilterIsUnclear() {
        assertNull(FileChooserMimePolicy.mimeTypesForAccept(null))
        assertNull(FileChooserMimePolicy.mimeTypesForAccept(emptyArray()))
        assertNull(FileChooserMimePolicy.mimeTypesForAccept(arrayOf("*/*")))
        assertNull(FileChooserMimePolicy.mimeTypesForAccept(arrayOf(".unknown")))
        assertNull(FileChooserMimePolicy.mimeTypesForAccept(arrayOf("not-a-mime")))
    }
}
