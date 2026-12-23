package org.podval.tools.besom

/** Cloudflare TXT content. Quote once. Split a raw value longer than 255 characters. */
object TxtValue:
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

  private def escapeChar(c: Char): String = c match
    case '"' => "\\\""
    case '\\' => "\\\\"
    case other => other.toString

  private def chunks(raw: String): Seq[String] =
    if raw.isEmpty then Seq("")
    else
      val (done, current) =
        raw.foldLeft((Vector.empty[String], "")) { (acc, c) =>
          val (done, current) = acc
          val escaped = escapeChar(c)
          if current.length + escaped.length > maxChunk && current.nonEmpty then
            (done :+ current, escaped)
          else
            (done, current + escaped)
        }
      if current.isEmpty then done else done :+ current
