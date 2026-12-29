package org.podval.tools.besom

/** Cloudflare TXT content. Quote once. Split a raw value longer than 255 characters. */
private[besom] object TxtValue:
  val maxChunk: Int = 255

  def quoted(raw: String): String =
    if raw.startsWith("\"") then
      throw IllegalArgumentException("TXT value is already quoted")
    chunks(raw).map(chunk => "\"" + chunk + "\"").mkString(" ")

  /** Compatibility path for a caller that already quoted and split the value, including DKIM. */
  def alreadyQuoted(value: String): String =
    if !value.startsWith("\"") || !value.endsWith("\"") then
      throw IllegalArgumentException("TXT value is not already quoted")
    value

  private def escapeCodePoint(codePoint: Int): String =
    if codePoint == '"' then "\\\""
    else if codePoint == '\\' then "\\\\"
    else new String(Character.toChars(codePoint))

  private def chunks(raw: String): Seq[String] =
    if raw.isEmpty then Seq("")
    else
      val codePoints = raw.codePoints().toArray.toSeq
      val (done, current) =
        codePoints.foldLeft((Vector.empty[String], "")) { (acc, codePoint) =>
          val (done, current) = acc
          val escaped = escapeCodePoint(codePoint)
          if current.length + escaped.length > maxChunk && current.nonEmpty then
            (done :+ current, escaped)
          else
            (done, current + escaped)
        }
      if current.isEmpty then done else done :+ current
