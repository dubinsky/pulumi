package org.podval.tools.besom

/** Cloudflare TXT content. Quote once. Split a raw value longer than 255 characters. */
object TxtValue:
  val maxChunk: Int = 255

  def quoted(raw: String): String =
    if raw.startsWith("\"") then
      throw IllegalArgumentException("TXT value is already quoted")
    chunks(raw).map(chunk => "\"" + escape(chunk) + "\"").mkString(" ")

  /** Compatibility path for a caller that already quoted and split the value, including DKIM. */
  def alreadyQuoted(value: String): String =
    if !value.startsWith("\"") || !value.endsWith("\"") then
      throw IllegalArgumentException("TXT value is not already quoted")
    value

  private def escape(value: String): String =
    value.flatMap {
      case '"' => "\\\""
      case '\\' => "\\\\"
      case c => c.toString
    }

  private def chunks(raw: String): Seq[String] =
    if raw.isEmpty then Seq("")
    else raw.grouped(maxChunk).toSeq
