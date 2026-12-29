package org.podval.tools.besom

import besom.{Context, Output}
import besom.api.gcp.storage.{BucketIamMember, BucketIamMemberArgs}

// Pulumi name is $bucketName/$principalResourceName/role:$role.
// AllUsers: the name segment and member are both "allUsers".
// pulumi import "gcp:storage/bucketIAMMember:BucketIAMMember" "<bucket>/allUsers/role:<role>" "b/<bucket> roles/<role> allUsers"
// Account: the name segment is serviceAccount:$id@$projectId; member is serviceAccount.member.
// pulumi import "gcp:storage/bucketIAMMember:BucketIAMMember" "<bucket>/serviceAccount:<id>@<project id>/role:<role>" "b/<bucket> roles/<role> serviceAccount:<id>@<project id>.iam.gserviceaccount.com"
private[besom] object BucketIam:
  private val allUsersMember: String = "allUsers"

  final class AllUsers(
    bucket: Bucket,
    role: String
  )(using ctx: Context) extends WithResources:
    override protected def build(): Seq[Output[BucketIamMember]] =
      Seq(BucketIamMember(
        Names.bucketIamName(bucket.name, allUsersMember, role),
        BucketIamMemberArgs(
          bucket = bucket.name,
          member = allUsersMember,
          role = Names.iamRole(role)
        ),
        ResourceOptions.gcpDependsOn(Seq(bucket.bucket))
      ))

  final class Account(
    bucket: Bucket,
    serviceAccount: ServiceAccount,
    role: String
  )(using ctx: Context) extends WithResources:
    override protected def build(): Seq[Output[BucketIamMember]] =
      Seq(BucketIamMember(
        Names.bucketIamName(bucket.name, serviceAccount.pulumiName, role),
        BucketIamMemberArgs(
          bucket = bucket.name,
          member = serviceAccount.member,
          role = Names.iamRole(role)
        ),
        ResourceOptions.gcpDependsOn(Seq(bucket.bucket, serviceAccount.account))
      ))
