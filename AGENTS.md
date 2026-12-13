# pulumi

This library's gate is `./gradlew check`.
Also compile the Besom program: `./gradlew -p domain-infra/besom compileScala`.
CI runs both.

A change here is not done until each checked-out infra consumer has run `./gradlew check`.
Those checkouts are `Podval/infra`, `OpenTorah/infra`, and `CognoMath/infra`.
Do not run `pulumi up` there.
The infra `AGENTS.md` allows `pulumi preview`.

A desktop includeBuild of this checkout is a different program from the published coordinate GitHub applies.
A push to this repository does not apply any stack.
Applying is a push to master of podval-infra, opentorah/infra, or cognomath/infra.
