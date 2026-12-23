package org.podval.tools.besom

/** Parsed DNS record. MX carries priority. Other types do not. */
enum Record derives CanEqual:
  case A(
    label: String,
    target: String,
    orangeCloud: Boolean,
    replace: Boolean
  )
  case Cname(
    label: String,
    target: String,
    orangeCloud: Boolean,
    replace: Boolean
  )
  case Txt(
    label: String,
    value: String,
    suffix: Option[String] = None,
    alias: Option[String] = None
  )
  case Mx(
    label: String,
    target: String,
    mxPriority: Double
  )

  def typ: String = this match
    case A(_, _, _, _) => "A"
    case Cname(_, _, _, _) => "CNAME"
    case Txt(_, _, _, _) => "TXT"
    case Mx(_, _, _) => "MX"

  def name: String = this match
    case A(label, _, _, _) => label
    case Cname(label, _, _, _) => label
    case Txt(label, _, _, _) => label
    case Mx(label, _, _) => label

  def content: String = this match
    case A(_, target, _, _) => target
    case Cname(_, target, _, _) => target
    case Txt(_, value, _, _) => value
    case Mx(_, target, _) => target

  def proxied: Boolean = this match
    case A(_, _, orangeCloud, _) => orangeCloud
    case Cname(_, _, orangeCloud, _) => orangeCloud
    case Txt(_, _, _, _) => false
    case Mx(_, _, _) => false

  def replaceCname: Boolean = this match
    case A(_, _, _, replace) => replace
    case Cname(_, _, _, replace) => replace
    case Txt(_, _, _, _) | Mx(_, _, _) => false

  def priority: Option[Double] = this match
    case Mx(_, _, mxPriority) => Some(mxPriority)
    case _ => None

  def pulumiSuffix: Option[String] = this match
    case Txt(_, _, suffix, _) => suffix
    case _ => None

  def pulumiAlias: Option[String] = this match
    case Txt(_, _, _, alias) => alias
    case _ => None
