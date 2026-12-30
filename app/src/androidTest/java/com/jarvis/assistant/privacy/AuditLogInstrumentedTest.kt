package com.jarvis.assistant.privacy

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jarvis.assistant.permission.RiskLevel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * AuditLog'ning Room orqali ishlashini HAQIQIY qurilma/emulyatorda tekshiradi
 * (unit-test emas — Room'ga xotiradagi (in-memory) baza kerak, bu faqat
 * instrumentatsiya muhitida ishlaydi). Ishga tushirish: `./gradlew
 * connectedAndroidTest` (emulyator yoki ulangan qurilma bilan).
 */
@RunWith(AndroidJUnit4::class)
class AuditLogInstrumentedTest {

    private lateinit var db: AuditDatabase

    @Before
    fun createDb() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // Haqiqiy fayl o'rniga xotiradagi baza — har bir test toza holatda
        // boshlanadi va qurilmada iz qoldirmaydi.
        db = Room.inMemoryDatabaseBuilder(context, AuditDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun yangi_yozuv_saqlanadi_va_oqiladi() = runBlocking {
        val dao = db.auditDao()

        dao.insert(
            AuditEntryEntity(
                timestampMillis = System.currentTimeMillis(),
                action = "WhatsApp ilovasini ochish",
                riskLevel = RiskLevel.LOW,
                approved = true,
                leftDevice = false
            )
        )

        val all = dao.getAll()
        assertEquals(1, all.size)
        assertEquals("WhatsApp ilovasini ochish", all[0].action)
        assertTrue(all[0].approved)
    }

    @Test
    fun yozuvlar_eng_yangisi_birinchi_boladi() = runBlocking {
        val dao = db.auditDao()

        dao.insert(
            AuditEntryEntity(
                timestampMillis = 1000L,
                action = "Birinchi amal",
                riskLevel = RiskLevel.LOW,
                approved = true,
                leftDevice = false
            )
        )
        dao.insert(
            AuditEntryEntity(
                timestampMillis = 2000L,
                action = "Ikkinchi amal",
                riskLevel = RiskLevel.HIGH,
                approved = false,
                leftDevice = true
            )
        )

        val all = dao.getAll()
        assertEquals(2, all.size)
        // ORDER BY timestamp_millis DESC — eng yangisi tepada.
        assertEquals("Ikkinchi amal", all[0].action)
        assertEquals("Birinchi amal", all[1].action)
    }

    @Test
    fun clearAll_hamma_yozuvlarni_ochiradi() = runBlocking {
        val dao = db.auditDao()
        dao.insert(
            AuditEntryEntity(
                timestampMillis = System.currentTimeMillis(),
                action = "O'chiriladigan yozuv",
                riskLevel = RiskLevel.MEDIUM,
                approved = true,
                leftDevice = false
            )
        )
        assertEquals(1, dao.getAll().size)

        dao.clearAll()

        assertEquals(0, dao.getAll().size)
    }

    @Test
    fun rad_etilgan_amal_ham_qayd_etiladi() = runBlocking {
        // Xavfsizlik nuqtai nazaridan muhim: foydalanuvchi "Yo'q" desa ham,
        // bu AuditLog'da saqlanishi kerak — faqat tasdiqlanganlar emas.
        val dao = db.auditDao()
        dao.insert(
            AuditEntryEntity(
                timestampMillis = System.currentTimeMillis(),
                action = "Rad etilgan SMS yuborish",
                riskLevel = RiskLevel.HIGH,
                approved = false,
                leftDevice = false
            )
        )

        val all = dao.getAll()
        assertEquals(1, all.size)
        assertEquals(false, all[0].approved)
    }
}
