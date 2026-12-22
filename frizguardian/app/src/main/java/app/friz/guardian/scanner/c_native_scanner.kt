package app.friz.guardian.scanner

object c_native_scanner {
    init {
        System.loadLibrary("frizscan")
    }

    external fun scan(snapshot: ByteArray, value: ByteArray): IntArray
}
