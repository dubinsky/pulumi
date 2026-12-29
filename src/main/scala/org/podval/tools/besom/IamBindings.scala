package org.podval.tools.besom

import besom.Output

// Builds one IAM binding per role using a static principal name, without an extra Output.flatMap.
private[besom] object IamBindings:
  def eachStaticRole[R](
    principalResourceName: String,
    roles: Seq[String]
  )(create: (String, String) => Output[R]): Seq[Output[R]] =
    roles.map(role => create(role, principalResourceName))
