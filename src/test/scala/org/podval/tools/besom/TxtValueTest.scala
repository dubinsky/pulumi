package org.podval.tools.besom

import org.scalatest.funsuite.AnyFunSuite

final class TxtValueTest extends AnyFunSuite:
  test("short raw values quote once"):
    assert(TxtValue.quoted("v=spf1 -all") == """"v=spf1 -all"""")
    assert(Names.quoteTxt("v=DMARC1; p=none") == """"v=DMARC1; p=none"""")

  test("a raw value longer than 255 characters splits and quotes each chunk"):
    val raw = "a" * 256
    val quoted = TxtValue.quoted(raw)
    assert(quoted == "\"" + ("a" * 255) + "\" \"" + "a" + "\"")
    val escaped = TxtValue.quoted("\\" * 200)
    assert(escaped == "\"" + ("\\\\" * 127) + "\" \"" + ("\\\\" * 73) + "\"")
    val emoji = "😀"
    val withEmoji = TxtValue.quoted(("a" * 254) + emoji)
    assert(withEmoji == "\"" + ("a" * 254) + "\" \"" + emoji + "\"")
    assert(withEmoji.contains(emoji))

  test("already-quoted DKIM keeps the caller bytes"):
    val caller = """"v=DKIM1; k=rsa; p=abc" "def""""
    assert(TxtValue.alreadyQuoted(caller) == caller)
    assert(Names.mailRecords("example.test", Some(caller))(1).content == caller)

  test("quoted rejects an already-quoted value and alreadyQuoted rejects a raw value"):
    val quoted = intercept[IllegalArgumentException](TxtValue.quoted("\"raw\""))
    assert(quoted.getMessage == "TXT value is already quoted")
    val raw = intercept[IllegalArgumentException](TxtValue.alreadyQuoted("raw"))
    assert(raw.getMessage == "TXT value is not already quoted")
