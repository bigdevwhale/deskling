package app.deskling

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import org.robolectric.shadows.ShadowLooper

/**
 * Runs [block] off the main thread while the main one keeps turning. `runBlocking` on it can hang for good: the app's start writes
 * its settings from the main thread, and a write of the test's own waits for that one.
 */
fun <T> pump(block: suspend CoroutineScope.() -> T): T {
    val r = CoroutineScope(Dispatchers.Default).async(block = block)
    val end = System.nanoTime() + 60_000_000_000L
    while (!r.isCompleted) {
        check(System.nanoTime() < end) { "still not done after a minute" }
        ShadowLooper.idleMainLooper(); Thread.sleep(2)
    }
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    return r.getCompleted()
}
