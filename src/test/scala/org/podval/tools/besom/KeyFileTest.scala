package org.podval.tools.besom

import org.scalatest.funsuite.AnyFunSuite

import java.nio.file.{Files, Path}

final class KeyFileTest extends AnyFunSuite:
  test("sibling Keys for the three infra checkouts"):
    assert(KeyFile.grokBotKeyFile(Path.of("/home/user/Podval/infra"), "podval-infra").toString ==
      "/home/user/Podval/Keys/grok-bot-podval-infra.json")
    assert(KeyFile.grokBotKeyFile(Path.of("/home/user/OpenTorah/infra"), "opentorah-infra").toString ==
      "/home/user/OpenTorah/Keys/grok-bot-opentorah-infra.json")
    assert(KeyFile.grokBotKeyFile(Path.of("/home/user/CognoMath/infra"), "cognomath-infra").toString ==
      "/home/user/CognoMath/Keys/grok-bot-cognomath-infra.json")

  test("Path.of(\"\") resolves against the working directory"):
    val cwd = Path.of("").toAbsolutePath
    assert(KeyFile.grokBotKeyFile(Path.of(""), "podval-infra").toString ==
      cwd.getParent.resolve("Keys").resolve("grok-bot-podval-infra.json").toString)

  test("a project directory at the filesystem root has no sibling Keys"):
    val caught = intercept[IllegalArgumentException] {
      KeyFile.grokBotKeyFile(Path.of("/"), "podval-infra")
    }
    assert(caught.getMessage == "project directory has no parent: /")

  test("write the key file only when it is missing or its contents differ"):
    val json = "{\"client_email\": \"a\", \"private_key\": \"b\"}\n"
    assert(KeyFile.shouldWriteCredentials(None, json) == true)
    assert(KeyFile.shouldWriteCredentials(Some(json), json) == false)
    assert(KeyFile.shouldWriteCredentials(Some(json.trim), json) == true)
    assert(KeyFile.shouldWriteCredentials(Some(json + "\n"), json) == true)
    assert(KeyFile.shouldWriteCredentials(Some(""), json) == true)

  test("tunnel token and google oauth files sit next to the grok-bot key"):
    assert(KeyFile.tunnelTokenFile(Path.of("/home/user/Podval/infra"), "gramps").toString ==
      "/home/user/Podval/Keys/cloudflared-gramps.token")
    assert(KeyFile.googleOAuthFile(Path.of("/home/user/Podval/infra"), "gramps").toString ==
      "/home/user/Podval/Keys/google-oauth-gramps.json")
    assert(KeyFile.tunnelTokenFile(Path.of("/home/user/OpenTorah/infra"), "gramps").toString ==
      "/home/user/OpenTorah/Keys/cloudflared-gramps.token")

  test("writeIfChanged creates mode 0600 and skips identical bytes"):
    val root = Files.createTempDirectory("secret-file")
    val keys = root.resolve("Keys")
    val keyFile = keys.resolve("cloudflared-gramps.token")
    try
      Files.createDirectory(keys)
      val first = "token-line\n"
      assert(KeyFile.writeIfChanged(keyFile, first) == keyFile.toString)
      assert(Files.readString(keyFile) == first)
      val mode = Files.getPosixFilePermissions(keyFile)
      val ownerReadWrite = java.nio.file.attribute.PosixFilePermissions.fromString("rw-------")
      assert(mode.equals(ownerReadWrite))
      val modified = Files.getLastModifiedTime(keyFile)
      assert(KeyFile.writeIfChanged(keyFile, first) == keyFile.toString)
      assert(Files.getLastModifiedTime(keyFile).equals(modified))
      assert(KeyFile.writeIfChanged(keyFile, "other-line\n") == keyFile.toString)
      assert(Files.readString(keyFile) == "other-line\n")
      assert(Files.getPosixFilePermissions(keyFile).equals(mode))
    finally
      Files.deleteIfExists(keyFile)
      if Files.exists(keys) then Files.delete(keys)
      Files.deleteIfExists(root)

  test("a missing Keys directory is named and is not created"):
    val root = Files.createTempDirectory("grok-bot-keys")
    val keys = root.resolve("Keys")
    val keyFile = keys.resolve("grok-bot-podval-infra.json")
    try
      val caught = intercept[IllegalArgumentException] {
        KeyFile.requireKeysDirectory(keyFile)
      }
      assert(caught.getMessage == s"Keys directory does not exist: $keys")
      assert(Files.exists(keys) == false)
      Files.createDirectory(keys)
      KeyFile.requireKeysDirectory(keyFile)
      assert(Files.exists(keyFile) == false)
    finally
      if Files.exists(keys) then Files.delete(keys)
      Files.deleteIfExists(root)
