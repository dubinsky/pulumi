package org.podval.tools.besom

import org.scalatest.funsuite.AnyFunSuite

import java.nio.charset.StandardCharsets
import java.util.Base64

final class ServiceAccountCredentialsTest extends AnyFunSuite:
  private val json = """{"client_email": "a@example-infra.iam.gserviceaccount.com", "private_key": "b"}"""

  test("plain JSON is kept and a trailing newline is dropped"):
    assert(ServiceAccountCredentials.json(json) == json)
    assert(ServiceAccountCredentials.json(json + "\n") == json)

  test("base64 credentials decode to the same JSON"):
    val encoded = Base64.getEncoder.encodeToString(json.getBytes(StandardCharsets.UTF_8))
    assert(ServiceAccountCredentials.json(encoded) == json)
    val wrapped = Base64.getMimeEncoder.encodeToString((json + "\n").getBytes(StandardCharsets.UTF_8))
    val mime = intercept[IllegalArgumentException](ServiceAccountCredentials.json(wrapped))
    assert(mime.getMessage == "service account key was not a credentials JSON file")

  test("a value that is not a credentials file fails without echoing it"):
    val caught = intercept[IllegalArgumentException] {
      ServiceAccountCredentials.json("{\"not\":\"a key\"}")
    }
    assert(caught.getMessage == "service account key was not a credentials JSON file")
    assert(!caught.getMessage.contains("a key"))
