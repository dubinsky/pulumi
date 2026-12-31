package org.podval.tools.besom

private[besom] opaque type UriPath = String

private[besom] object UriPath:
  def apply(value: String): UriPath =
    if !value.startsWith("/") || value.exists(_.isWhitespace) || value.contains("\"") ||
      value.contains("\\") || value.contains("?") || value.contains("#")
    then
      throw IllegalArgumentException(s"URI path is not valid: $value")
    value

  extension (path: UriPath) def value: String = path
