package org.podval.tools.besom

import besom.{Context, Output}

// eachRole waits for an Output principal name. eachStaticRole takes a name that is
// already a String, so the constructor runs in resources without that bind.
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

  def eachStaticRole[R](
    principalResourceName: String,
    roles: Seq[String]
  )(create: (String, String) => Output[R]): Seq[Output[R]] =
    roles.map(role => create(role, principalResourceName))
