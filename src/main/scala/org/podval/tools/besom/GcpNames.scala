package org.podval.tools.besom

// GCP Pulumi names and IAM strings.
private[besom] object GcpNames:
  val ignoreInitialGroupConfig: String = "initialGroupConfig"
  val ignoreCreateIgnoreAlreadyExists: String = "createIgnoreAlreadyExists"
  val ignoreRulesetName: String = "name"
  
  
  // Provider member string for an Account. IAM registration uses this string.
  // The key id is the Pulumi name, not this string.
  def serviceAccountMemberName(id: String, projectId: String): String =
    s"serviceAccount:$id@$projectId.iam.gserviceaccount.com"
  
  // GCP resource name for Key.serviceAccountId. Not the Pulumi name and not the IAM member.
  def serviceAccountResourceName(id: String, projectId: String): String =
    s"projects/$projectId/serviceAccounts/$id@$projectId.iam.gserviceaccount.com"
  
  
  
  
  
  
  
  
  // OrganizationIam, ProjectIam, and BucketIam prepend roles/. Callers pass unprefixed ids.
  // ServiceAccountKey passes a full roles/… string and does not call this.
  def iamRole(role: String): String = s"roles/${Role.predefined(role).value}"
  
  // Google-managed agent service-<projectNumber>@gcp-sa-<service>.iam.gserviceaccount.com.
  // The ProjectIam name segment is this member, suffix included. Account's Pulumi name drops it.
  def serviceAgentEmail(projectNumber: String, service: String): String =
    s"service-$projectNumber@gcp-sa-$service.iam.gserviceaccount.com"
  
  def serviceAgentMember(projectNumber: String, service: String): String =
    s"serviceAccount:${serviceAgentEmail(projectNumber, service)}"
  
  def mailbox(localPart: String, domain: String): String = s"$localPart@$domain"
  
  
  
  // MEMBER, plus OWNER and MANAGER when those flags are set. Group maps each name to a role arg.
  def groupMembershipRoles(owner: Boolean, manager: Boolean): List[String] =
    List(GroupRole.Member.value) ++
      (if owner then List(GroupRole.Owner.value) else Nil) ++
      (if manager then List(GroupRole.Manager.value) else Nil)
  
  val objectViewerRole: String = "storage.objectViewer"
  val objectAdminRole: String = "storage.objectAdmin"
  
  val publicAccessPreventionInherited: String = "inherited"
  val publicAccessPreventionEnforced: String = "enforced"
  
  // Public website buckets inherit so the allUsers objectViewer binding can take effect.
  // Private buckets enforce, so a later allUsers grant cannot make them public.
  def publicAccessPrevention(isPublic: Boolean): String =
    if isPublic then publicAccessPreventionInherited else publicAccessPreventionEnforced
  
  def userResourceName(localPart: String, domain: String): String =
    s"user:${mailbox(localPart, domain)}"
  
  // gcp:project and the program's infra project id are the same string. The key name uses the
  // program argument, outside any flatMap. This check fails the run when the config disagrees.
  def requireInfraProjectId(configured: String, infraProjectId: String): String =
    if configured != infraProjectId then
      throw IllegalArgumentException(
        s"gcp:project is '$configured' but this program's infra project id is '$infraProjectId'"
      )
    infraProjectId
