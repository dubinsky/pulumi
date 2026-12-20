# pulumi

This library's gate is `./gradlew check`.
Also compile the Besom program: `./gradlew -p domain-infra/besom compileScala`.
CI runs both.

A change here is not done until each checked-out infra consumer has run `./gradlew check`.
Those checkouts are `Podval/infra`, `OpenTorah/infra`, and `CognoMath/infra`.
Before merging a code change in `dubinsky/pulumi`, run read-only
`pulumi preview --stack dev --diff --non-interactive` in all three infra consumers against this checkout via
composite build (`includeBuild`) to verify no unintended resource diffs.
A cloud agent without Pulumi credentials cannot run those previews and must note that they were not run,
so the Bot or desktop runs them before merge.
Do not run `pulumi up`, `pulumi refresh`, `pulumi import`, or state surgery.

GitHub applies the source graph against master of this repository.
A desktop includeBuild of this checkout is that program when this checkout is on master.
A push to this repository does not apply any stack.
Applying is a push to master of podval-infra, opentorah/infra, or cognomath/infra.
