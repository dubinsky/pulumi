package org.podval.tools.besom

import besom.Output

// Stack forces every Output in this Seq, including a resource built inside flatMap.
// The type stays Seq[Output[?]] because one component mixes resource types and Output is invariant.
// A ComponentResource parent would change every child URN.
// `resources` is final, so a subclass cannot override it with `def` and register a second URN.
abstract class WithResources:
  final lazy val resources: Seq[Output[?]] = build()
  protected def build(): Seq[Output[?]]

object WithResources:
  // Main calls this once, after groups() and dnsZones() have already run.
  // That order is when the constructors register. `resources` is a final lazy val,
  // so a second call returns the same Outputs and does not register again.
  def apply(components: Seq[WithResources]): Seq[Output[?]] = components.flatMap(_.resources)
