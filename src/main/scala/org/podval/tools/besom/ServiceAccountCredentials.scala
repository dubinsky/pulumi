package org.podval.tools.besom

import java.nio.charset.StandardCharsets
import java.util.Base64

import scala.annotation.tailrec

// Besom-free so tests can lock the decode. The provider returns the JSON
// base64-encoded, or sometimes already as JSON. The stack output is the JSON
// text, without a trailing newline. `pulumi stack output` adds one when the
// value is redirected to a file.
private[besom] object ServiceAccountCredentials:
  def json(privateKey: String): String =
    val trimmed = privateKey.trim
    val decoded =
      if trimmed.startsWith("{") then trimmed
      else
        try
          val bytes = Base64.getDecoder.decode(trimmed)
          if Base64.getEncoder.encodeToString(bytes) != trimmed then
            throw IllegalArgumentException("service account key was not a credentials JSON file")
          new String(bytes, StandardCharsets.UTF_8)
        catch case _: IllegalArgumentException =>
          throw IllegalArgumentException("service account key was not a credentials JSON file")
    val body = decoded.stripSuffix("\n").stripSuffix("\r")
    val keys = jsonObjectKeys(body)
    if !keys.contains("client_email") || !keys.contains("private_key") then
      throw IllegalArgumentException("service account key was not a credentials JSON file")
    body

  private def fail: Nothing =
    throw IllegalArgumentException("service account key was not a credentials JSON file")

  // Strict object parse: quoted keys only. A substring match is not enough.
  private def jsonObjectKeys(body: String): Set[String] =
    val trimmed = body.trim
    if !trimmed.startsWith("{") || !trimmed.endsWith("}") then fail
    parseMembers(trimmed.drop(1).trim, Set.empty)

  @tailrec
  private def parseMembers(rest: String, keys: Set[String]): Set[String] =
    val afterWs = rest.dropWhile(_.isWhitespace)
    if afterWs.startsWith("}") then
      if afterWs.drop(1).trim.nonEmpty then fail
      keys
    else
      val (key, afterKey) = parseString(afterWs)
      val afterColon = afterKey.dropWhile(_.isWhitespace)
      if !afterColon.startsWith(":") then fail
      val afterValue = skipValue(afterColon.drop(1).dropWhile(_.isWhitespace))
      val next = afterValue.dropWhile(_.isWhitespace)
      if next.startsWith(",") then parseMembers(next.drop(1), keys + key)
      else if next.startsWith("}") then
        if next.drop(1).trim.nonEmpty then fail
        keys + key
      else fail

  private def parseString(rest: String): (String, String) =
    if !rest.startsWith("\"") then fail
    @tailrec
    def loop(remaining: String, acc: String): (String, String) =
      if remaining.isEmpty then fail
      remaining.head match
        case '"' => (acc, remaining.tail)
        case '\\' =>
          if remaining.tail.isEmpty then fail
          loop(remaining.tail.tail, acc + remaining.tail.head)
        case c => loop(remaining.tail, acc + c)
    loop(rest.tail, "")

  private def skipValue(rest: String): String =
    if rest.isEmpty then fail
    rest.head match
      case '"' => parseString(rest)._2
      case '{' => skipNested(rest, '{', '}')
      case '[' => skipNested(rest, '[', ']')
      case _ =>
        val (value, after) = rest.span(c => c != ',' && c != '}')
        if value.trim.isEmpty then fail
        after

  private def skipNested(rest: String, open: Char, close: Char): String =
    @tailrec
    def loop(remaining: String, depth: Int, inString: Boolean, escape: Boolean): String =
      if remaining.isEmpty then fail
      val c = remaining.head
      val tail = remaining.tail
      if inString then
        if escape then loop(tail, depth, inString = true, escape = false)
        else if c == '\\' then loop(tail, depth, inString = true, escape = true)
        else if c == '"' then loop(tail, depth, inString = false, escape = false)
        else loop(tail, depth, inString = true, escape = false)
      else if c == '"' then loop(tail, depth, inString = true, escape = false)
      else if c == open then loop(tail, depth + 1, inString = false, escape = false)
      else if c == close then
        if depth == 1 then tail
        else loop(tail, depth - 1, inString = false, escape = false)
      else loop(tail, depth, inString = false, escape = false)
    loop(rest, 0, inString = false, escape = false)
