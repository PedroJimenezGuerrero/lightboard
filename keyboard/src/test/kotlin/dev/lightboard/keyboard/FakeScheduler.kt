package dev.lightboard.keyboard

class FakeScheduler : Scheduler {
    private class Job(val due: Long, val block: () -> Unit)

    private var now = 0L
    private val jobs = mutableListOf<Job>()

    override fun postDelayed(delayMs: Long, block: () -> Unit): Cancellable {
        val job = Job(now + delayMs, block)
        jobs.add(job)
        return Cancellable { jobs.remove(job) }
    }

    fun advance(ms: Long) {
        val end = now + ms
        while (true) {
            val job = jobs.filter { it.due <= end }.minByOrNull { it.due } ?: break
            jobs.remove(job)
            now = job.due
            job.block()
        }
        now = end
    }
}
