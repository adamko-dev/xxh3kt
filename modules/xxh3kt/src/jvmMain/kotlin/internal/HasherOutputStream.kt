package dev.adamko.xxh3kt.internal

import java.io.OutputStream

/** Feeds written bytes straight into [hasher], counting them. */
internal class HasherOutputStream(private val hasher: Xxh3Hasher) : OutputStream() {
  var byteCount = 0L
    private set

  private var detached = false

  override fun write(b: Int) {
    checkAttached()
    hasher.updateByte(b.toByte())
    byteCount += 1
  }

  override fun write(b: ByteArray, off: Int, len: Int) {
    checkAttached()
    hasher.update(b, off, len)
    byteCount += len
  }

  /** Ends the value: later writes would corrupt the next one, so they fail. */
  fun detach() {
    detached = true
  }

  private fun checkAttached() {
    check(!detached) {
      "The OutputStream can only be used inside the lambda it was passed to"
    }
  }
}
