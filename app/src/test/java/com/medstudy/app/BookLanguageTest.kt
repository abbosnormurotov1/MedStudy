package com.medstudy.app

import com.medstudy.app.data.ResourceItem
import org.junit.Assert.*
import org.junit.Test

class BookLanguageTest {
    private fun pdf(path:String,id:Int)=ResourceItem(id,1,1,"Sarlavha","Название","Title","","","","Fan","Предмет","Subject","PDF",path)
    @Test fun contentLanguageIsExplicitAndLessonPdfsNeverLeakIntoBookSections() {
        val uz=pdf("books/uz.pdf",1);val ru=pdf("books/ru.pdf",2);val en=pdf("books/en.pdf",3);val lesson=pdf("lessons/anatomy_intro.pdf",4)
        val catalog=mapOf(uz.assetPath to BookLanguage.UZ,ru.assetPath to BookLanguage.RU,en.assetPath to BookLanguage.EN)
        val all=listOf(uz,ru,en,lesson)
        assertEquals(listOf(uz),libraryBooks(all,BookLanguage.UZ,catalog))
        assertEquals(listOf(ru),libraryBooks(all,BookLanguage.RU,catalog))
        assertEquals(listOf(en),libraryBooks(all,BookLanguage.EN,catalog))
        assertEquals(listOf(uz,ru,en),libraryBooks(all,catalog=catalog))
        assertTrue(libraryBooks(all).isEmpty())
    }
}
