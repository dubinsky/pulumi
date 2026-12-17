package org.podval.tools.besom

import besom.{Context, Output}
import besom.api.gcp.serviceaccount.{Account, IamMember, IamMemberArgs, Key, KeyArgs}

// JSON key for grok-bot. terraform@ creates it, so terraform@ needs key admin on this
// account before the key resource. grok-bot does not: iam.serviceAccountViewer covers keys.get.
// The provider returns the JSON base64-encoded. credentials is the decoded JSON, a secret
// Output. Main exports it as grokBotKey. The program does not write a file.
final class ServiceAccountKey(
  accountPulumiName: String,
  account: Output[Account],
  keyAdmins: Seq[(String, Output[Account])]
)(using ctx: Context) extends WithResources:

  // Register these during preview. A for-comprehension would wait for the account name and the
  // preview would not show the key. ResourceOptions.gcpServiceAccountKey passes these as dependsOn, so the
  // key is still created after key admin is granted.
  private val keyAdminMembers: Seq[Output[IamMember]] =
    keyAdmins.map { (label, admin) =>
      IamMember(Names.serviceAccountKeyAdminName(accountPulumiName, label), IamMemberArgs(
        serviceAccountId = account.flatMap(_.name),
        member = admin.flatMap(_.member),
        // Full role id. Names.iamRole would prepend roles/ again.
        role = "roles/iam.serviceAccountKeyAdmin"
      ), ResourceOptions.gcp())
    }

  val key: Output[Key] =
    Key(Names.serviceAccountKeyName(accountPulumiName), KeyArgs(
      serviceAccountId = account.flatMap(_.name),
      privateKeyType = "TYPE_GOOGLE_CREDENTIALS_FILE"
    ), ResourceOptions.gcpServiceAccountKey(keyAdminMembers))

  // privateKey is a provider secret. Output.secret keeps the decoded JSON secret
  // if that flag were ever dropped. The export grokBotKey forces this map.
  // The value is not logged.
  val credentials: Output[String] =
    key.flatMap(_.privateKey).map(ServiceAccountCredentials.json).flatMap(json => Output.secret(json))

  override protected def build(): Seq[Output[?]] = keyAdminMembers :+ key :+ credentials
