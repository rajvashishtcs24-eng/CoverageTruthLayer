package com.truthlayer.m0.checks

import android.content.Context
import com.truthlayer.m0.data.FeasibilityDatabase
import com.truthlayer.m0.data.StorageResult
import com.truthlayer.m0.data.TestRecord
import java.util.UUID

/**
 * M0 Spike: Tests Room database write and read performance.
 */
class StorageChecker(private val context: Context) {

    suspend fun check(): StorageResult {
        return try {
            val db = FeasibilityDatabase.getInstance(context)
            val dao = db.testRecordDao()

            val testId = UUID.randomUUID().toString()
            val record = TestRecord(
                id = testId,
                timestamp = System.currentTimeMillis(),
                payload = """{"test": "m0_feasibility_spike", "value": 42}"""
            )

            // Write test
            val writeStart = System.currentTimeMillis()
            dao.insert(record)
            val writeDuration = System.currentTimeMillis() - writeStart

            // Read test
            val readStart = System.currentTimeMillis()
            val retrieved = dao.getById(testId)
            val readDuration = System.currentTimeMillis() - readStart

            val readOk = retrieved?.id == testId

            // Cleanup
            dao.deleteAll()

            StorageResult(
                writeSucceeded = true,
                readSucceeded = readOk,
                writeTimeMs = writeDuration,
                readTimeMs = readDuration,
                error = if (!readOk) "Record not found after insert" else null
            )
        } catch (e: Exception) {
            StorageResult(
                writeSucceeded = false,
                readSucceeded = false,
                writeTimeMs = null,
                readTimeMs = null,
                error = e.message
            )
        }
    }
}
