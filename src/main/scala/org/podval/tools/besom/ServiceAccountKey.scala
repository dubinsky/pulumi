package org.podval.tools.besom

import besom.{Context, Output}
import besom.api.gcp.serviceaccount.{IamMember, IamMemberArgs, Key, KeyArgs}

// JSON key for grok-bot. terraform@ creates it, so terraform@ needs key admin on this
// account before the key resource. grok-bot does not: iam.serviceAccountViewer covers keys.get.
// The provider returns the JSON base64-encoded. credentials is the decoded JSON, a secret
// Output. Main exports it as grokBotKey. The program does not write a file.
private[besom] final class ServiceAccountKey(
  account: ServiceAccount,
  keyAdmins: Seq[(String, ServiceAccount)]
)(using ctx: Context) extends WithResources:

  // Register these during preview. dependsOn keeps the key after key admin is granted.
  private val keyAdminMembers: Seq[Output[IamMember]] =
    keyAdmins.map { (label, admin) =>
      IamMember(Names.serviceAccountKeyAdminName(account.pulumiName, label), IamMemberArgs(
        serviceAccountId = account.resourceName,
        member = admin.member,
        // Full role id. Names.iamRole would prepend roles/ again.
        role = "roles/iam.serviceAccountKeyAdmin"
      ), ResourceOptions.gcpDependsOn(Seq(account.account, admin.account)))
    }

  val key: Output[Key] =
    Key(Names.serviceAccountKeyName(account.pulumiName), KeyArgs(
      serviceAccountId = account.resourceName,
      privateKeyType = "TYPE_GOOGLE_CREDENTIALS_FILE"
    ), ResourceOptions.gcpServiceAccountKey(keyAdminMembers))

  // privateKey is a provider secret. Output.secret keeps the decoded JSON secret
  // if that flag were ever dropped. The export grokBotKey forces this map.
  // The value is not logged.
  val credentials: Output[String] =
    key.flatMap(_.privateKey).map(ServiceAccountCredentials.json).flatMap(json => Output.secret(json))

  override protected def build(): Seq[Output[?]] = keyAdminMembers :+ key :+ credentials
