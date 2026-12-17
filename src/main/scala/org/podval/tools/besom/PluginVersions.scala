package org.podval.tools.besom

// Inline so CustomResourceOptions sees a constant. Besom rejects a runtime val there.
// Plugin versions and Besom artifact coordinates are different strings.
// 0.5.2 is besom-core and the language plugin. It is not the -core.0.5 suffix.
private[besom] object PluginVersions:
  inline val besomCore = "0.5.2"
  inline val gcp = "9.0.0"
  inline val gcpArtifact = "9.0.0-core.0.5"
  inline val cloudflare = "6.20.0"
  inline val cloudflareArtifact = "6.20.0-core.0.5"
  inline val random = "4.18.2"
  inline val randomArtifact = "4.18.2-core.0.5"
