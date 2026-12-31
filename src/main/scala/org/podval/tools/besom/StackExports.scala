package org.podval.tools.besom

import besom.{Context, Encoder, Output}
import besom.internal.Result
import com.google.protobuf.struct.Value

// A stack returns this from resources or zeroTrust. Main collects those carriers
// and registers the names. build() forces the Outputs and registers no resource.
// Export names are chosen here, in the stack (cloudflaredGrampsToken), not on a library resource.
final class StackExports private (entries: Seq[StackExports.Entry]) extends WithResources:
  def exportNames: Seq[String] = entries.map(_.name)

  private[besom] def encoded: Seq[Context ?=> Result[(String, Value)]] = entries.map(_.encode)

  override protected def build(): Seq[Output[?]] = entries.map(_.value)

object StackExports:
  def apply(entries: (String, Output[String])*): StackExports =
    new StackExports(entries.map { (name, value) => Entry.capture(name, value) })

  private[besom] def register(
    stack: besom.Stack,
    carriers: Seq[StackExports]
  )(using Context): besom.Stack =
    Main.requireExportPairNames(carriers.flatMap(_.exportNames))
    besom.RuntimeExports.add(stack, carriers.flatMap(_.encoded))

  private final class Entry(
    val name: String,
    val value: Output[?],
    val encode: Context ?=> Result[(String, Value)]
  )

  private object Entry:
    // Encoder[Output[A]] renders the secret bit into the Value. The Output is not mapped.
    def capture[A](name: String, value: Output[A])(using enc: Encoder[Output[A]]): Entry =
      new Entry(
        name,
        value,
        (ctx: Context) ?=> enc.encode(value)(using ctx).map { (_, rendered) => (name, rendered) }
      )
