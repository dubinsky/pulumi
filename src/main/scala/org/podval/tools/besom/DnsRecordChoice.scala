package org.podval.tools.besom

// Name arm and options kind returned together by Names.dnsRecordChoice.
// DnsZone.record matches on both. Besom types stay out so tests can lock the choice.
private[besom] enum DnsRecordNameArm derives CanEqual:
  case ReplaceCname
  case Suffixed(suffix: String)
  case Plain

private[besom] enum DnsRecordOptionsKind derives CanEqual:
  case ReplaceCnameOptions(aliasName: String)
  case AliasOptions(aliasName: String)
  case PlainOptions

private[besom] final case class DnsRecordChoice(
  arm: DnsRecordNameArm,
  options: DnsRecordOptionsKind
) derives CanEqual
