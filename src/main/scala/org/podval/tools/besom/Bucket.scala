package org.podval.tools.besom

import besom.{Context, NonEmptyString, Output}
import besom.api.gcp.storage.inputs.{BucketVersioningArgs, BucketWebsiteArgs}
import besom.api.gcp.storage.{BucketArgs, Bucket as BucketGCP}

object Bucket:
  /** GCS website pages. At least one page is guaranteed at construction. */
  enum Pages derives CanEqual:
    case MainPage(suffix: String)
    case NotFoundPage(page: String)
    case Both(mainPageSuffix: String, notFoundPage: String)

    private[besom] def mainPage: Option[String] = this match
      case MainPage(suffix) => Some(suffix)
      case NotFoundPage(_) => None
      case Both(suffix, _) => Some(suffix)

    private[besom] def notFound: Option[String] = this match
      case MainPage(_) => None
      case NotFoundPage(page) => Some(page)
      case Both(_, page) => Some(page)

  /** Bucket visibility and optional website configuration. Website buckets are always public. */
  enum Access derives CanEqual:
    case Private
    case Public
    case Website(pages: Pages)

    private[besom] def isPublic: Boolean = this match
      case Private => false
      case Public | Website(_) => true

    private[besom] def websitePages: Option[Pages] = this match
      case Website(pages) => Some(pages)
      case Private | Public => None

// pulumi import "gcp:storage/bucket:Bucket" "<name>" "<name>"
final class Bucket(
  project: Project,
  val name: NonEmptyString,
  location: BucketLocation,
  storageClass: StorageClass = StorageClass.Standard,
  forceDestroy: Boolean = false,
  access: Bucket.Access = Bucket.Access.Private,
  serviceAccount: Option[ServiceAccount] = None,
  // None omits the field so an existing bucket does not diff. Main enables it on the state bucket.
  versioning: Option[Boolean] = None
)(using ctx: Context) extends WithResources:

  private val websiteArgs: Option[BucketWebsiteArgs] = access.websitePages.map { pages =>
    BucketWebsiteArgs(
      mainPageSuffix = pages.mainPage,
      notFoundPage = pages.notFound
    )
  }

  val bucket: Output[BucketGCP] = BucketGCP(name, BucketArgs(
    project = project.id,
    // Pulumi name and GCS name are this same string. state.$domain has no type prefix.
    name = name,
    storageClass = storageClass.value,
    location = location.value,
    // Public reads are the BucketIam binding. Private buckets enforce prevention
    // so a later allUsers grant cannot make them public.
    publicAccessPrevention = Names.publicAccessPrevention(access.isPublic),
    uniformBucketLevelAccess = true,
    forceDestroy = forceDestroy,
    // Omit website when the bucket has no pages. AlterRebbe sets notFoundPage only.
    website = websiteArgs,
    versioning = versioning.map(enabled => BucketVersioningArgs(enabled = enabled))
  ), ResourceOptions.gcpDependsOn(Seq(project.project)))

  override protected def build(): Seq[Output[?]] =
    val forPublic: Option[BucketIam.AllUsers] =
      Option.when(access.isPublic)(BucketIam.AllUsers(this, Names.objectViewerRole))
    val forServiceAccount: Option[BucketIam.Account] =
      serviceAccount.map(serviceAccount => BucketIam.Account(this, serviceAccount, Names.objectAdminRole))

    Seq(bucket) ++ WithResources(
      forPublic.toList ++
      forServiceAccount.toList
    )
