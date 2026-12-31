package org.podval.tools.besom

private[besom] opaque type Email = String

private[besom] object Email:
  def apply(value: String): Email =
    val bad =
      value != value.trim ||
      value.exists(_.isWhitespace) ||
      !value.contains('@') ||
      value.startsWith("@") ||
      value.endsWith("@")
    if bad then
      throw IllegalArgumentException(s"allowed email is not an address: $value")
    value

  extension (email: Email) def value: String = email

  def requireAllowed(emails: Seq[String]): Seq[Email] =
    if emails.isEmpty then
      throw IllegalArgumentException("allowed email list is empty")
    val parsed = emails.map(Email(_))
    val duplicate = parsed.map(_.value).diff(parsed.map(_.value).distinct)
    if duplicate.nonEmpty then
      throw IllegalArgumentException(s"duplicate allowed email ${duplicate.head}")
    parsed
