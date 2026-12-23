package org.podval.tools.besom

import besom.api.gcp.serviceaccount.Account
import besom.{Context, NonEmptyString, Output}
import besom.api.gcp.storage.inputs.{BucketVersioningArgs, BucketWebsiteArgs}
import besom.api.gcp.storage.{BucketArgs, Bucket as BucketGCP}

// pulumi import "gcp:storage/bucket:Bucket" "<name>" "<name>"
final class Bucket(
  project: Project,
  name: NonEmptyString,
  location: String,
  storageClass: String = "STANDARD",
  forceDestroy: Boolean = false,
  notFoundPage: Option[String] = None,
  isPublic: Boolean = false,
  serviceAccount: Option[ServiceAccount] = None,
  // Directory index. Games website buckets pass Some("index.html").
  mainPageSuffix: Option[String] = None,
  // None omits the field so an existing bucket does not diff. Main enables it on the state bucket.
  versioning: Option[Boolean] = None
)(using ctx: Context) extends WithResources:
  val bucket: Output[BucketGCP] = BucketGCP(name, BucketArgs(
    project = project.project.projectId,
    // Pulumi name and GCS name are this same string. state.$domain has no type prefix.
    name = name,
    storageClass = storageClass,
    location = location,
    // Public reads are the BucketIam binding. Private buckets enforce prevention
    // so a later allUsers grant cannot make them public.
    publicAccessPrevention = Names.publicAccessPrevention(isPublic),
    uniformBucketLevelAccess = true,
    forceDestroy = forceDestroy,
    // Omit website when both pages are unset. AlterRebbe sets notFoundPage only.
    website = Option.when(mainPageSuffix.isDefined || notFoundPage.isDefined)(BucketWebsiteArgs(
      mainPageSuffix = mainPageSuffix,
      notFoundPage = notFoundPage
    )),
    versioning = versioning.map(enabled => BucketVersioningArgs(enabled = enabled))
  ), ResourceOptions.gcp())

  override protected def build(): Seq[Output[?]] = {
    val forPublic: Option[BucketIam[Principal.AllUsers.type]] =
      Option.when(isPublic)(BucketIam(this, Output(Principal.AllUsers), Names.objectViewerRole))
    val forServiceAccount: Option[BucketIam[Account]] =
      serviceAccount.map(serviceAccount => BucketIam(this, serviceAccount.account, Names.objectAdminRole))

    Seq(bucket) ++ WithResources(
      forPublic.toList ++
      forServiceAccount.toList
    )
  }
