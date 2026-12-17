package org.podval.tools.besom

import besom.Output

final case class User(name: String, domain: String) derives CanEqual:
  def email: String = Names.mailbox(name, domain)
  def resourceName: String = Names.userResourceName(name, domain)

object User:
  // All three programs call this. The shared call site is administrators.
  // CognoMath also passes it as group owners and members. Returns User.
  def user(name: String)(using gcp: Gcp): User = User(name, gcp.domain)

  // One membership per person. Owners keep MEMBER and OWNER. A manager who is also an
  // owner is that same membership, with MANAGER added. members -- owners -- managers.
  private[besom] def groupPeople(
    owners: Seq[User],
    managers: Seq[User],
    members: Seq[User]
  ): Seq[(User, Boolean, Boolean)] =
    val ownerSet = owners.toSet
    val managerSet = managers.toSet
    val ownerPeople = owners.distinct.map(user => (user, true, managerSet.contains(user)))
    val managerPeople =
      managers.distinct.filterNot(ownerSet.contains).map(user => (user, false, true))
    val memberPeople = members.distinct
      .filterNot(user => ownerSet.contains(user) || managerSet.contains(user))
      .map(user => (user, false, false))
    ownerPeople ++ managerPeople ++ memberPeople

  // ProjectIam needs Output[A]. Firebase calls this for nina.dubinsky and eric.karnowski.
  def userOutput(name: String)(using gcp: Gcp): Output[User] = Output(User(name, gcp.domain))

