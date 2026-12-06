package dev.adamko.xxh3kt.internal

import java.lang.invoke.MethodHandles
import java.lang.invoke.VarHandle
import java.nio.ByteOrder

// Little-endian reads compile to a single load on JDK 17 (unlike byte-by-byte assembly).
private val LONG_LE: VarHandle = MethodHandles.byteArrayViewVarHandle(LongArray::class.java, ByteOrder.LITTLE_ENDIAN)
private val INT_LE: VarHandle = MethodHandles.byteArrayViewVarHandle(IntArray::class.java, ByteOrder.LITTLE_ENDIAN)

internal actual fun ByteArray.readLong(index: Int): Long =
  LONG_LE.get(this, index) as Long

internal actual fun ByteArray.readUInt32(index: Int): Long {
  val value = INT_LE.get(this, index) as Int
  return Integer.toUnsignedLong(value)
}
