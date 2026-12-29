package org.podval.tools.besom

final class DnsZones(val all: Seq[DnsZone]):
  DnsZones.requireDistinctDomains(all.map(_.domain))

  private val byDomain: Map[String, DnsZone] = all.map(zone => zone.domain -> zone).toMap

  def apply(domain: String): DnsZone =
    byDomain.getOrElse(
      domain,
      throw IllegalArgumentException(s"DNS zone $domain is not defined")
    )

object DnsZones:
  private[besom] def requireDistinctDomains(domains: Seq[String]): Unit =
    val duplicate = domains.diff(domains.distinct)
    if duplicate.nonEmpty then
      throw IllegalArgumentException(s"duplicate DNS zone: ${duplicate.head}")
