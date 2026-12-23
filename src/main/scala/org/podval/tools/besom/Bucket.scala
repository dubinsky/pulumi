package org.podval.tools.besom

import besom.{Context, NonEmptyString, Output}
import besom.api.gcp.storage.inputs.{BucketVersioningArgs, BucketWebsiteArgs}
import besom.api.gcp.storage.{BucketArgs, Bucket as BucketGCP}

object Bucket:
  /** Website pages belong only on a public bucket. At least one page is required. */
  enum Website derives CanEqual:
    case NoWebsite
    case Pages(
      mainPageSuffix: Option[String] = None,
      notFoundPage: Option[String] = None
    )

  private[besom] def requireWebsite(name: String, website: Website, isPublic: Boolean): Unit =
    website match
      case Website.Pages(mainPageSuffix, notFoundPage) =>
        if !isPublic then
          throw IllegalArgumentException(s"website pages require a public bucket: $name")
        if mainPageSuffix.isEmpty && notFoundPage.isEmpty then
          throw IllegalArgumentException(s"website bucket $name has no pages")
      case Website.NoWebsite =>
        ()

// pulumi import "gcp:storage/bucket:Bucket" "<name>" "<name>"
final class Bucket(
  project: Project,
  val name: NonEmptyString,
  location: BucketLocation,
  storageClass: StorageClass = StorageClass.Standard,
  forceDestroy: Boolean = false,
  website: Bucket.Website = Bucket.Website.NoWebsite,
  isPublic: Boolean = false,
  serviceAccount: Option[ServiceAccount] = None,
  // None omits the field so an existing bucket does not diff. Main enables it on the state bucket.
  versioning: Option[Boolean] = None
)(using ctx: Context) extends WithResources:
  Bucket.requireWebsite(name, website, isPublic)

  private val websiteArgs: Option[BucketWebsiteArgs] = website match
    case Bucket.Website.NoWebsite => None
    case Bucket.Website.Pages(mainPageSuffix, notFoundPage) =>
      Some(BucketWebsiteArgs(
        mainPageSuffix = mainPageSuffix,
        notFoundPage = notFoundPage
      ))

  val bucket: Output[BucketGCP] = BucketGCP(name, BucketArgs(
    project = project.id,
    // Pulumi name and GCS name are this same string. state.$domain has no type prefix.
    name = name,
    storageClass = storageClass.value,
    location = location.value,
    // Public reads are the BucketIam binding. Private buckets enforce prevention
    // so a later allUsers grant cannot make them public.
    publicAccessPrevention = Names.publicAccessPrevention(isPublic),
    uniformBucketLevelAccess = true,
    forceDestroy = forceDestroy,
    // Omit website when the bucket has no pages. AlterRebbe sets notFoundPage only.
    website = websiteArgs,
    versioning = versioning.map(enabled => BucketVersioningArgs(enabled = enabled))
  ), ResourceOptions.gcpDependsOn(Seq(project.project)))

  override protected def build(): Seq[Output[?]] = {
    val forPublic: Option[BucketIam[Principal.AllUsers.type]] =
      Option.when(isPublic)(BucketIam(this, Output(Principal.AllUsers), Names.objectViewerRole))
    val forServiceAccount: Option[BucketIam.Account] =
      serviceAccount.map(serviceAccount => BucketIam.Account(this, serviceAccount, Names.objectAdminRole))

    Seq(bucket) ++ WithResources(
      forPublic.toList ++
      forServiceAccount.toList
    )
  }
