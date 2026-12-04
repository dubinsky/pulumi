package org.podval.tools.besom

import java.nio.charset.StandardCharsets
import java.util.Base64

// Besom-free so tests can lock the decode. The provider returns the JSON
// base64-encoded, or sometimes already as JSON. The stack output is the JSON
// text, without a trailing newline. `pulumi stack output` adds one when the
// value is redirected to a file.
private[besom] object ServiceAccountCredentials:
  def json(privateKey: String): String =
    val trimmed = privateKey.trim
    val decoded =
      if trimmed.startsWith("{") then trimmed
      else new String(Base64.getMimeDecoder.decode(trimmed), StandardCharsets.UTF_8)
    val body = decoded.stripSuffix("\n").stripSuffix("\r")
    if !body.contains("\"client_email\"") || !body.contains("\"private_key\"") then
      throw IllegalArgumentException("service account key was not a credentials JSON file")
    body
