package com.medstudy.app

import com.medstudy.app.data.ResourceItem

internal enum class BookLanguage(val code: String) {
    UZ("UZ"), RU("RU"), EN("EN");
    fun title(uiLanguage: String) = when(this) {
        UZ -> localized(uiLanguage, "O‘zbek tilidagi kitoblar", "Книги на узбекском", "Books in Uzbek")
        RU -> localized(uiLanguage, "Rus tilidagi kitoblar", "Книги на русском", "Books in Russian")
        EN -> localized(uiLanguage, "Ingliz tilidagi kitoblar", "Книги на английском", "Books in English")
    }
    companion object { fun from(code: String) = entries.firstOrNull { it.code == code } }
}

/** Each author-supplied book must declare its CONTENT language explicitly, independent of UI locale. */
internal val approvedBookLanguages: Map<String, BookLanguage> = emptyMap()
internal val approvedBookPaths: Set<String> get() = approvedBookLanguages.keys
internal fun libraryBooks(resources: List<ResourceItem>, language: BookLanguage? = null, catalog: Map<String, BookLanguage> = approvedBookLanguages): List<ResourceItem> =
    resources.filter { it.materialType == "PDF" && it.assetPath in catalog &&
        (language == null || catalog[it.assetPath] == language) }
