# pulumi

This library's gate is `./gradlew build`.
Also compile the Besom program: `./gradlew -p domain-infra/besom compileScala`.
CI runs both.

A desktop includeBuild of this checkout is a different program from the published coordinate GitHub applies.
A push to this repository does not apply any stack.
Applying is a push to master of podval-infra, opentorah/infra, or cognomath/infra.
