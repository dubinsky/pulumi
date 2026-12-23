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

enum TunnelService derives CanEqual:
  case Http(url: String)
  case Status404

  def value: String = this match
    case Http(url) => url
    case Status404 => "http_status:404"

enum GroupRole derives CanEqual:
  case Member
  case Owner
  case Manager

  def value: String = this match
    case Member => "MEMBER"
    case Owner => "OWNER"
    case Manager => "MANAGER"
