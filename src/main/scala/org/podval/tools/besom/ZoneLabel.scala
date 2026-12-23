package org.podval.tools.besom

opaque type ZoneLabel = String

object ZoneLabel:
  /** `gramps.podval.org` in zone `podval.org` is the record name `gramps`. */
  def parse(hostname: String, zoneDomain: String): ZoneLabel =
    val suffix = "." + zoneDomain
    if hostname == zoneDomain then "@"
    else if hostname.endsWith(suffix) then hostname.stripSuffix(suffix)
    else throw IllegalArgumentException(s"$hostname is not in zone $zoneDomain")

  extension (label: ZoneLabel) def value: String = label
