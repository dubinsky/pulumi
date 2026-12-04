package org.podval.tools.besom

import java.nio.file.{Files, Path, StandardCopyOption}
import java.nio.file.attribute.PosixFilePermissions

// Besom-free so tests can lock the path. The JVM working directory under pulumi is the
// project directory (Besom runs `gradlew run` there, and JavaExec's workingDir is the
// Gradle project directory), so Path.of("") is the checkout that contains Pulumi.yaml.
private[besom] object KeyFile:
  def grokBotKeyFile(projectDirectory: Path, infraProjectId: String): Path =
    keysDirectory(projectDirectory).resolve(s"grok-bot-$infraProjectId.json")

  // cloudflared tunnel run token. One file per tunnel name.
  def tunnelTokenFile(projectDirectory: Path, tunnelName: String): Path =
    keysDirectory(projectDirectory).resolve(s"cloudflared-$tunnelName.token")

  // Origin app's Google OAuth client (id and secret). Not the Cloudflare Access client.
  def googleOAuthFile(projectDirectory: Path, appName: String): Path =
    keysDirectory(projectDirectory).resolve(s"google-oauth-$appName.json")

  private def keysDirectory(projectDirectory: Path): Path =
    val absolute = projectDirectory.toAbsolutePath
    val parent = absolute.getParent
    if parent == null then
      throw IllegalArgumentException(s"project directory has no parent: $absolute")
    parent.resolve("Keys")

  // Missing file, or bytes that are not the decoded JSON. Same contents: leave the file alone.
  def shouldWriteCredentials(existing: Option[String], decodedJson: String): Boolean =
    !existing.contains(decodedJson)

  // Do not create Keys. A missing directory fails and names the path.
  def requireKeysDirectory(keyFile: Path): Unit =
    val keysDirectory = keyFile.getParent
    if keysDirectory == null || !Files.isDirectory(keysDirectory) then
      val expected = if keysDirectory == null then keyFile else keysDirectory
      throw IllegalArgumentException(s"Keys directory does not exist: $expected")

  // Mode 0600. Same bytes: leave the file alone, including its mtime.
  // contents is not part of any exception text.
  def writeIfChanged(keyFile: Path, contents: String): String =
    requireKeysDirectory(keyFile)
    if shouldWriteCredentials(existing(keyFile), contents) then
      val tmp = keyFile.resolveSibling(keyFile.getFileName.toString + ".tmp")
      Files.writeString(tmp, contents)
      Files.setPosixFilePermissions(tmp, PosixFilePermissions.fromString("rw-------"))
      Files.move(tmp, keyFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    keyFile.toString

  private def existing(path: Path): Option[String] =
    if Files.isRegularFile(path) then Some(Files.readString(path)) else None
