package org.podval.tools.besom

enum BucketLocation derives CanEqual:
  case Us
  case UsEast1

  def value: String = this match
    case Us => "US"
    case UsEast1 => "us-east1"

enum StorageClass derives CanEqual:
  case Standard

  def value: String = this match
    case Standard => "STANDARD"

enum SessionDuration derives CanEqual:
  case Hours24

  def value: String = this match
    case Hours24 => "24h"

/** Origin service for a tunnel route. `Http` requires an `http` or `https` URL with a host.
  * The scheme is accepted in any case. The string is kept unchanged. Path, query, and userinfo stay allowed.
  * This is a library rule. `cloudflared` itself accepts scheme-less origins.
  */
enum TunnelService derives CanEqual:
  case Http private (url: String)

  def value: String = this match
    case Http(url) => url

object TunnelService:
  object Http:
    def apply(url: String): TunnelService.Http =
      requireHttpUrl(url)
      new TunnelService.Http(url)

  def requireHttpUrl(url: String): String =
    if url.exists(_.isWhitespace) then
      throw IllegalArgumentException(s"tunnel HTTP service is not an HTTP URL: $url")
    val uri =
      try java.net.URI(url).parseServerAuthority()
      catch
        case _: java.net.URISyntaxException =>
          throw IllegalArgumentException(s"tunnel HTTP service is not an HTTP URL: $url")
    val scheme = Option(uri.getScheme).map(_.toLowerCase(java.util.Locale.ROOT)).getOrElse("")
    val host = Option(uri.getHost).getOrElse("")
    if (scheme != "http" && scheme != "https") || host.isEmpty then
      throw IllegalArgumentException(s"tunnel HTTP service is not an HTTP URL: $url")
    url

private[besom] enum GroupRole derives CanEqual:
  case Member
  case Owner
  case Manager

  def value: String = this match
    case Member => "MEMBER"
    case Owner => "OWNER"
    case Manager => "MANAGER"
