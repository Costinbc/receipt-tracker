package com.example.receipttracker.data.sync

import androidx.work.ListenableWorker.Result
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class SyncWorkerResultTest {

    @Test
    fun `no network is retried`() {
        assertEquals(Result.retry(), SyncWorker.resultFor(IOException("offline")))
    }

    @Test
    fun `server errors and rate limits are retried`() {
        assertEquals(Result.retry(), SyncWorker.resultFor(http(503)))
        assertEquals(Result.retry(), SyncWorker.resultFor(http(429)))
    }

    @Test
    fun `a rejected request is not retried`() {
        assertEquals(Result.failure(), SyncWorker.resultFor(http(401)))
        assertEquals(Result.failure(), SyncWorker.resultFor(IllegalStateException()))
    }

    private fun http(code: Int) = HttpException(Response.error<Unit>(code, "".toResponseBody()))
}
