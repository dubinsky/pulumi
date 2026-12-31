package org.podval.tools.besom

import besom.Output

// Builds one IAM binding per role using a static principal name, without an extra Output.flatMap.
private[besom] object IamBindings:
  // First repeated role, in list order. Each caller list is checked on its own:
  // the same role on an organization and on a project is two different URNs.
  def requireDistinctRoles(principalResourceName: String, roles: Seq[String]): Unit =
    val duplicate = roles.diff(roles.distinct)
    if duplicate.nonEmpty then
      throw IllegalArgumentException(s"duplicate IAM role ${duplicate.head} for $principalResourceName")

  // First repeated user, in list order. The Pulumi name includes the user email, so a repeat is the same URN.
  def requireDistinctUsers(projectId: String, users: Seq[User]): Unit =
    val duplicate = users.diff(users.distinct)
    if duplicate.nonEmpty then
      throw IllegalArgumentException(
        s"duplicate project IAM user ${duplicate.head.email} in project $projectId"
      )

  def eachStaticRole[R](
    principalResourceName: String,
    roles: Seq[String]
  )(create: (String, String) => Output[R]): Seq[Output[R]] =
    requireDistinctRoles(principalResourceName, roles)
    roles.map(role => create(role, principalResourceName))
