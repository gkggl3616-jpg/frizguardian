package app.friz.guardian.scanner

object c_native_scanner {
    init {
        System.loadLibrary("frizscan")
    }

    external fun scan_int32(snapshot: ByteArray, value: Int): IntArray
}
