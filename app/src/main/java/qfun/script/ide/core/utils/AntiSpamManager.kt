package qfun.script.ide.core.utils

object AntiSpamManager {
    private val timestamps = mutableListOf<Long>()
    private var cooldownUntil = 0L

    
    fun checkAccess(): Pair<Boolean, Long> {
        val now = System.currentTimeMillis()
        
        
        if (now < cooldownUntil) {
            return false to ((cooldownUntil - now) / 1000)
        }

        
        timestamps.removeAll { now - it > 5_000 }
        timestamps.add(now)

        
        if (timestamps.size >= 5) {
            cooldownUntil = now + 10_000
            timestamps.clear()
            return false to 10L
        }

        return true to 0L
    }
}