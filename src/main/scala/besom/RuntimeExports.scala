package besom

import besom.internal.{Exports, Result}
import com.google.protobuf.struct.{Struct, Value}

// besom-core 0.5.2 Export.applyDynamicNamedImpl rejects a runtime sequence
// (`exports(entries *)` does not compile). This is that named-argument merge.
// Each Value was rendered by Encoder[Output[A]], which copies the secret bit.
object RuntimeExports:
  def add(
    stack: Stack,
    encoded: Seq[Context ?=> Result[(String, Value)]]
  )(using ctx: Context): Stack =
    if encoded.isEmpty then stack
    else
      val results: Seq[Result[(String, Value)]] = encoded.map(run => run(using ctx))
      val exports = Exports(
        Result.sequence(results).map { pairs =>
          Struct(fields = pairs.toMap)
        }
      )
      besom.internal.Stack(stack.getExports.merge(exports), stack.getDependsOn)
