# Changelog
All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/), and this project adheres to
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.10.0] - 2026-12-31
- change: `DnsZone` rejects a path redirect whose resolved host is not proxied by that zone. Google Sites default hosts fail; pass `hosts = Some(Seq(domain))`. A host proxied only by a later `proxiedCname` is rejected.
- change: `TunnelService.Http` rejects a value that is not an `http` or `https` URL with a host.
- docs: `DnsZone.dkim` is the already-quoted Cloudflare TXT value, and the README lists `pathRedirects` and `verifications`.
- change: `ProjectIam.users` rejects a repeated user before registering bindings.
- change: `DnsZone.dmarc` `rua` is a list of mailboxes, emitted as comma-separated `mailto:` URIs. Omitting `rua` writes no `rua`. An explicit empty list fails. Duplicate mailboxes fail case-insensitively. A single mailbox stays available as a string overload. Callers of `DmarcPolicy.None(Some("mailbox"))` switch to the string or Seq form.
- change: allowed emails reject a repeated address, and path redirects reject the same path when the resolved hosts intersect.
- change: host-redirect hosts and targets, bucket Flexible-SSL hosts, and path-redirect hosts are lowercased in Cloudflare expressions. Pulumi names keep the zone domain as given.
- fix: a path-redirect target converts a Unicode host with `IDN.toASCII`, and rejects an empty port, port 0, and a port above 65535. An underscore host stays rejected.
- fix: `UriPath` rejects a backslash, `?`, and `#`, and `PathRedirect.to` must be an absolute `http` or `https` URL with a host and no userinfo. The scheme is accepted in any case. A query on `to` is rejected because `preserveQueryString` drops it.
- change: `DnsZone` validates each path redirect before registering the zone, and resolved path-redirect hosts are lowercased in the match expression.
- docs: README states the CAA records `DnsZone` writes and that Cloudflare also publishes additional CAA records that are not library-managed.
- test: lock `DnsZone.record` to `Names.dnsRecordChoice`, including each name arm and the options mapping.
- fix: `ProjectId` and `ServiceAccountId` reject a trailing hyphen.
- fix: host-redirect targets go through `Hostname`, and `Hostname` rejects a backslash as well as a quote.
- change: IAM role lists reject a repeated role before a binding URN is registered.
- change: remove `Main.additionalExports`. Stack outputs belong on `StackExports`. `StackExports.register` rejects an empty or duplicate export name instead of keeping the last value.

## [0.9.0] - 2026-12-28
- feat: support multi-hostname `RemoteTunnel` via `RemoteTunnel.Route`, bind `SelfHostedAccess` to `RemoteTunnel.Route`, validate tunnel route labels before registering tunnel resources, and add `TunnelledApp` combining a single-route `RemoteTunnel` and `SelfHostedAccess`.
- change: remove unused `AccessNames.accessSessionDuration`, `TunnelService.Status404`, and `CloudFlare`'s unused `Context` parameter; restrict internal-only types (`GroupRole`, `Record`, `TxtValue`, `Role`, `Email`, `Hostname`, `UriPath`, `ZoneLabel`, `BucketIam`, `ServiceAccountKey`) to `private[besom]`; anonymize test IDs.
- change: remove unused IAM/DNS abstractions (`OrganizationIam`, `ServiceAgent`, `Principal`, `IamBindings.eachRole`, `Role.custom`, `Web.Custom`, `Record.Cname.replace`, `ZoneRecords.apexMode`, `AccessNames.cloudflareAccessCallback`, `TunnelToken.dnsLabel`), switch `BucketIam.AllUsers` to a static member string, fix stale `AlterRebbe` comments, and lock `defaultGrokBotServiceAccountOrganizationRoles`.
- change: replace `Bucket`'s `(website, isPublic)` pair with a single `Bucket.Access` (`Private`, `Public`, `Website(Bucket.Pages)`) ADT so private website and 0-page website buckets cannot be constructed.
- change: pass `DnsZones` (validating distinct zone domains with `zones(domain)` lookup) to `Main.zeroTrust`, pass `GoogleOAuthClient` directly to `GoogleAccessIdentityProvider`, and pass `GoogleAccessIdentityProvider` directly to `SelfHostedAccess`.
- chore: set `applicationDefaultJvmArgs = ['-Xss8m']` in the sample `domain-infra/besom/build.gradle`.
- change: move duplicate-service validation from `Main` into `Project` so every project rejects repeated services before registration.
- feat: default `Web.GitHubPages` `proxied` and `alwaysUseHttps` to `true`, and add `DnsZone.aliases(canonical)(domains*)`.
- feat: default `Main.groups`, `Main.resources`, `Group` membership/role lists and optional `displayName` (`Option[String] = None`), and `ServiceAccount` role lists.
- change: add static `User` support (`ProjectIam(project, user, roles)` and `ProjectIam.users(project, users, roles)`) and `User(name)` / `User.all(names*)`; remove `User.user` and `User.userOutput`.
- fix: skip `pulumi-preview.yaml` on Dependabot and fork pull requests, and do not fail the job when posting the PR comment fails.
- test: lock Pulumi CLI, Besom language plugin, and `composite-checkout` parity across `pulumi-up.yaml` and `pulumi-preview.yaml`.
- docs: fix the README Access `--target` bootstrap snippet, cross-reference `Groups Reader` in Catch-All, and set `CLOUDFLARE_API_TOKEN` in the sample `.envrc`.
- chore: dependency updates
- docs: README and `GoogleAccessIdentityProvider` record the Cloudflare provider 6.20.0
  Access planning bug and the `--target` workaround, and the Google Auth Platform
  consent-screen scopes.

## [0.8.0] - 2026-12-24
- docs: README records that each organization's `grok-bot` service account needs the Google Workspace
  admin role `Groups Reader` to refresh Cloud Identity groups.
  A new consumer assigns that role before relying on `pulumi preview --refresh`.
  `pulumi-preview.yaml` runs preview without `--refresh` and does not read those groups.
- change: `settings.gradle` and the sample call `acceptBesomCoreVersions()`.
- feat: reusable `pulumi-preview.yaml` runs a read-only preview for consumer pull requests.
  It uses the same CI secrets as `pulumi-up.yaml`.
  A non-empty diff is commented on the pull request and does not fail the job.
- change: `Bucket` takes a `Website` ADT. Website pages are allowed only on a public bucket.
  `Project`, `ServiceAccount`, and `CloudFlare` parse GCP and Cloudflare ids at construction.
- change: `DnsZone` takes a `Web` enum. `proxied` and `alwaysUseHttps` live only on the cases that use them.
  `Record`, `Email`, `ZoneLabel`, `Hostname`, `UriPath`, and closed enums replace the corresponding strings.
  `Names` re-exports `ZoneRecords`, `RedirectRules`, `TunnelToken`, `AccessNames`, and `GcpNames`.
  Inline Pulumi names stay on `Names`. `TxtValue` is a separate change.
- change: `TxtValue` quotes, escapes, and splits TXT content once.
  SPF, DMARC, and verification records use the raw value.
  DKIM still accepts the already-quoted caller text so live bytes stay unchanged.
- change: `Project.id`, `Bucket.name`, `ServiceAccount.pulumiName`, and Group email are plain strings.
  IAM and child resources use those strings and `dependsOn` instead of re-reading them through `Output.flatMap`.
- change: `DnsZone` returns resources as the zone, then `registrationOrder`.
  Constructors still run in `registrationOrder`. `returnedOrder` is removed.
- change: the sample stack file does not set `gcp:version` or `cloudflare:version`.
  `PluginVersionsTest` checks that those keys stay absent.
- change: the library publishes Besom as `api`.
  The sample and the stacks depend on this library and do not repeat the Besom coordinates.
- README uses a live Maven Central badge and `<version>` in the sample library coordinate.
- change: rename the remaining `terraform` Scala identifiers to Pulumi.
  `displayName` is `Pulumi`. The service account id stays `terraform`.
- feat: `Bucket` accepts `mainPageSuffix` and `versioning`.
  Unset fields are omitted so existing buckets do not diff.
  The Pulumi state bucket enables object versioning.
- feat: names with no mail emit RFC 7505 null MX (`0 .`).
  `DnsZone.dmarc` sets DMARC `p=` and optional `rua`. Defaults stay Workspace `p=none` and no-mail `p=reject`, both with no `rua`.
- feat: every zone sets SSL/TLS encryption mode `ssl` to `full`.
  Bucket website hosts still get Flexible SSL from the Configuration Rule, because a GCS website bucket serves HTTP only.
- change: drop the unused explicit `provider:gcp` and `provider:cloudflare` resources.
  Resources already use the default provider and pin the plugin version on `ResourceOptions`.
  The `project` stack export is the configured infra project id.
- chore: CI runs `build` and `-p domain-infra/besom compileScala` as two `gradle-arguments` lines in the `build` job.
- fix: extra CNAMEs whose target is `DnsZone.BUCKET` are orange-cloud. The zone gets a Configuration Rule that sets Flexible SSL on those hosts, so HTTPS terminates at Cloudflare and the origin stays HTTP.
- change: private buckets set `publicAccessPrevention` to `enforced`. Public website buckets keep `inherited`.
- Pushing a `v*` tag no longer starts Maven Central publication.
  `publish.yaml` (`workflow_dispatch` on `master`) is the publishing entry.
- feat: `infraProjectServiceNames` and `pulumiServiceAccountOrganizationRoles` default to the lists the stacks shared.
  A stack extends a list with `super`.
  A repeated service name fails before `Project` registers the services.
- feat: `StackExports` is a `WithResources`.
  `Main` collects it from `resources` and `zeroTrust` and exports those names.
  A repeated name, or a name `Main` already exports, fails.
  Secret outputs stay secret.
  `additionalExports` still runs after those names.
- fix: billing account lookup passes `open = true`. An optional billing account id looks the account up by id. Projects still receive the invoke's id.
- fix: a path redirect matches the zone apex and `www`, or the hosts `PathRedirect` is given. An empty host list fails before the zone is registered.
- fix: CNAME checks reserve `_dmarc`, and `google._domainkey` when DKIM is set, and reject a label that is not lowercase.
- fix: `GoogleOAuthClient` reads config with `getString`. A missing key is the library's own error. The value stays secret.
- change: `DnsZone` rejects duplicate CNAME labels, a CNAME on `@` or `www`, a `proxiedCname` on a taken label, and two verifications with the same id, before the zone resource is registered.
- change: Always Use HTTPS is always set, `on` or `off`. An ordinary zone that is not proxied and did not set `alwaysUseHttps` is `off`.
- change: `User` is a case class. A person in both `owners` and `members` is one membership. `Group.managers` defaults to empty (`MEMBER` and `MANAGER`). `Group.group` is the group resource.
- change: `GoogleOAuthClient` replaces only a missing-key `ConfigError`. Other config failures propagate.
- change: `gcp:project` must equal the program's infra project id.
- change: the sample drops the retired Sonatype snapshots repository and `mavenLocal()`. The Terraform sample and `README-terraform.adoc` are removed.
- chore: CI `push` runs on `master` only, so a pull-request branch is not built twice.
- Apply plugin id `org.podval.tools.scala` 2.5.0.
- change: `WithResources` is an abstract class. `resources` is a final lazy val of `build()`, so a second read does not register another URN.
- change: apex SPF and verification TXT use the DNS name `@`. Each keeps a Pulumi alias of its previous logical name (`dnsRecord:<zone>-TXT-<zone>` and `dnsRecord:<zone>-TXT-<zone>-<id>`).
- change: provider resource options live on `ResourceOptions`.
- change: `Group` parameters are `(owners, managers, members, organizationRoles)`. `managers` still defaults to empty.
- change: `DnsZone` is a final class.
- change: the `terraform` service account description is "Service Account for Pulumi". The account id stays `terraform`.
- chore: the devcontainer image is Java 25.
- chore: dependency updates

## [0.7.0] - 2026-12-08
- change: `grokBotKey` is a secret stack output of the decoded grok-bot credentials JSON.
  The program no longer writes `Keys/grok-bot-$project.json`.
- feat: remotely-managed Cloudflare Tunnel (`RemoteTunnel`), proxied tunnel CNAME (`DnsZone.proxiedCname`), Access
  self-hosted application (`SelfHostedAccess`), and a Google Access identity provider (`GoogleAccessIdentityProvider`).
  `Main.zeroTrust` is where a stack builds them; the default is empty.
  The tunnel secret is `random.RandomBytes` (32).
  The run token is built locally (`RemoteTunnel.token`, a secret Output) as cloudflared's `TunnelToken.Encode`.
  A stack exports it from `additionalExports`.
  Ingress sets `httpHostHeader` to the public hostname and ends in `http_status:404`.
- change: `GoogleOAuthClient(name)` reads required Pulumi secret config `googleOAuth:<name>ClientId` and
  `googleOAuth:<name>ClientSecret` (`GoogleOAuthClient("gramps").clientId`, `.clientSecret`).
  The name must be non-empty.
  A missing key fails naming `googleOAuth:<name>ClientId`.
  `GoogleOAuthConfig` and the fixed keys `accessClientId`, `accessClientSecret`, `appClientId`, and `appClientSecret`
  are removed.
  One name per Google OAuth web client: `cloudflareAccess` is shared by every Access app in the account; each origin app
  with its own Google sign-in uses its own name.
  GCP has no resource for an ordinary external OAuth web client with a custom redirect URI (`gcp.iap.Client` is the
  shut-down IAP API; `gcp.iam.OauthClient` is workforce identity).
- feat: `DnsZone.verifications` — extra apex TXT records (Google Search Console `google-site-verification=<token>`),
  quoted like SPF.
  Pulumi name `dnsRecord:<zone>-TXT-<apex>-<id>` does not collide with the SPF record.
  Default empty.
- chore: Scala 3.10.1.
- feat: `grok-bot` is a read-only service account for `pulumi preview` and `preview --refresh`.
  Organization roles default to `browser`, `iam.securityReviewer`, `iam.serviceAccountViewer`,
  `serviceusage.serviceUsageViewer`, `billing.viewer`, and `storage.bucketViewer` (override
  `grokBotServiceAccountOrganizationRoles`).
  `terraform` keeps `iam.serviceAccountKeyAdmin` on that service account; `grok-bot` does not.
  `storage.objectViewer` is granted on the state bucket only.
- fix: pin GCP `9.0.0` and Cloudflare `6.20.0` on the provider, each resource, and the GCP invokes, so a newer installed
  plugin does not take over the default provider.
- change: Workspace `_dmarc` is `p=none` only (no `rua=`), so receivers stop mailing aggregate reports to `dub@`.
- feat: `DnsZone.pathRedirects` — exact-path 301s in the zone Single Redirect ruleset.

## [0.6.0] - 2026-09-16
- fix: `DnsZone` emits `always_use_https` ZoneSetting only when `proxied` or `alwaysUseHttps` is set (skip DNS-only
  GitHub zones).
- feat: `DnsZone.alias` — orange-cloud dummy A for `@`/`www` and a 301 Single Redirect to the canonical host.
- feat: Google-hosted `www` (`ghs.googlehosted.com`): orange-cloud dummy A on the apex and 301 to `www`, leave `www`
  DNS-only.
- fix: redirect ruleset is named `default` (zone entrypoint); ignore `name` so existing `redirect` rulesets are not
  replaced (Cloudflare 400: one ruleset per phase).
- feat: every zone gets `min_tls_version` 1.2, DNSSEC `active`, and CAA `issue`/`issuewild` for `pki.goog` and
  `letsencrypt.org`.
- feat: Workspace zones get `_dmarc` `p=none` (`rua=mailto:dub@<domain>`); zones without DKIM get SPF `-all` and
  `_dmarc` `p=reject`.

## [0.5.0] - 2026-09-11
- Gradle: match `xml` (JDK 25, Scala 3.9, foojay, nmcp 1.6.2 in settings, versions 0.61.0, configuration cache).
- dep: Besom 0.5.1, GCP 9.0.0-core.0.5, Cloudflare 6.20.0-core.0.5.
- feat: `DnsZone` `proxied` (orange-cloud apex and `www`) and `alwaysUseHttps` (zone setting).
- fix: ignore GCP `Group.initialGroupConfig` and `GroupMembership.createIgnoreAlreadyExists` so provider upgrades do not
  replace existing groups.

## [0.2.0] - 2024-07-03
- cleanup: no more raw Pulumi, only Besom
- cleanup: various
- dep: Besom 0.3.2
- dep: Besom GCP 3:7.26.0-core.0.3
- update: Gradle 8.9-rc-1

## [0.1.0] - 2024-02-20
- cleanup: no more Terraform
- cleanup: Builder is more explicit
- chore: dependency updates

## [0.0.4] - 2024-02-18
- feat: Besom support
- docs: Besom support
- fix: Pulumi/Besom dependencies are compileOnly
- Besom 0.2.1 (getOrganization, getBillingAccount)
- Besom GCP Provider 7
- chore: minor cleanup
- chore: dependencies and Gradle update

## [0.0.2] - 2023-08-30
- chore: cleanup
- docs: blog post

## [0.0.1] - 2023-08-24
- initial check-in
- chore: transplanting the blog post
