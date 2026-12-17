package org.podval.tools.besom

import besom.{Context, Output}

// The resource constructor stays inside the flatMap, called from `create`.
// Lifting it out is a separate change. This only shares the role loop.
private[besom] object IamBindings:
  def eachRole[A: Principal, R](
    principal: Output[A],
    roles: Seq[String]
  )(create: (String, String) => Output[R])(using Context): Seq[Output[R]] =
    for role <- roles yield
      for
        principalResourceName <- principal.principalResourceName
        result <- create(role, principalResourceName)
      yield result
