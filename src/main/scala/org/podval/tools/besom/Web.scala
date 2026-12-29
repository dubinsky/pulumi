package org.podval.tools.besom

/** Apex web mode. Each case carries only the options that apply to it. */
enum Web derives CanEqual:
  /** GitHub Pages: CNAME `@` to `www` and `www` to `www`. */
  case GitHubPages(www: String, proxied: Boolean = true, alwaysUseHttps: Boolean = true)
  /** Google Sites origin: dummy A on `@`, DNS-only CNAME `www` to `ghs.googlehosted.com`. */
  case GoogleSites
  /** Auxiliary domain: dummy A on `@` and `www`, 301 to `canonical`. */
  case Alias(canonical: String)
  /** Ordinary CNAME apex that is not GitHub Pages. */
  case Custom(www: String, proxied: Boolean, alwaysUseHttps: Boolean)

object Web:
  def apexMode(web: Web): ApexMode = web match
    case Alias(_) => ApexMode.Alias
    case GoogleSites => ApexMode.GoogleOrigin
    case GitHubPages(_, _, _) | Custom(_, _, _) => ApexMode.Ordinary

  def www(web: Web): String = web match
    case GitHubPages(www, _, _) => www
    case GoogleSites => Names.googleHostedCname
    case Alias(canonical) => canonical
    case Custom(www, _, _) => www

  def proxied(web: Web): Boolean = web match
    case GitHubPages(_, proxied, _) => proxied
    case Custom(_, proxied, _) => proxied
    case GoogleSites | Alias(_) => false

  def alwaysUseHttps(web: Web): Boolean = web match
    case GitHubPages(_, _, alwaysUseHttps) => alwaysUseHttps
    case Custom(_, _, alwaysUseHttps) => alwaysUseHttps
    case GoogleSites | Alias(_) => false
