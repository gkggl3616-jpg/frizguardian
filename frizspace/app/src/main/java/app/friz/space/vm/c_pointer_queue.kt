package app.friz.space.vm

data class pointer_t(val x: Int, val y: Int, val down: Boolean) {
    fun arguments(): String {
        val horizontal = """{"type":"abs","data":{"axis":"x","value":$x}}"""
        val vertical = """{"type":"abs","data":{"axis":"y","value":$y}}"""
        val button = """{"type":"btn","data":{"button":"left","down":$down}}"""
        return """{"events":[$horizontal,$vertical,$button]}"""
    }
}

class c_pointer_queue {
    private val pending = ArrayDeque<pointer_t>()
    private var pressed = false

    @Synchronized
    fun submit(x: Float, y: Float, down: Boolean) {
        val point = pointer_t(normalize(x), normalize(y), down)
        if (down && pressed && pending.size > 1 && pending.last().down && pending[pending.lastIndex - 1].down)
            pending.removeLast()

        if (pending.size >= limit) {
            pending.clear()
            pending.addLast(point.copy(down = false))
        }
        pending.addLast(point)
        pressed = down
    }

    @Synchronized
    fun take(): pointer_t? = pending.removeFirstOrNull()

    @Synchronized
    fun clear() {
        pending.clear()
        pressed = false
    }

    private fun normalize(value: Float) = (value.coerceIn(0f, 1f) * 32767).toInt()

    companion object {
        private const val limit = 48
    }
}
