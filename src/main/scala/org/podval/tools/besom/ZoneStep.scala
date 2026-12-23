package org.podval.tools.besom

// Steps of one DnsZone.
// Names.registrationOrder is when the direct calls inside resources register.
// DnsZone.resources returns Zone, then that sequence. Names.returnedOrder is the previous
// returned Seq and stays until a live preview of the new return order is empty.
// Zone is only in the returned sequence: Zone(...) already ran in the class body.
// ExtraCnames may also register the bucket Flexible SSL ruleset.
// Redirects is the redirect ruleset. It registers last.
private[besom] enum ZoneStep derives CanEqual:
  case Mail
  case ExtraCnames
  case ApexAndWww
  case AlwaysHttps
  case MinTls
  case Ssl
  case Dnssec
  case Caa
  case Redirects
  case Zone
