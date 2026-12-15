## 4.0.0 (2026-12-15)

- Breaking change: Project has been upgraded and now requires Java 25 to run.
- New feature: Added support for RDF 1.2 / RDF4J 6.0.0 Triple Terms (`RDF_12_TRIPLE_TERM`) and W3C RDF 1.2 Basic
  Encoding / Proposition Form (`RDF_INTEROPERABILITY_VOCABULARY`).
- New feature: Option `--sequenceConversionTypeBlacklist` can now be used to specify Neo4j properties whose sequence
  values will be converted into RDF using the alternate sequence conversion strategy (e.g. `SEPARATE_LITERALS` when
  global setting is `RDF_COLLECTION`, or vice versa).
- Updated Java dependencies to their latest versions, including RDF4J to 6.1.0 and Neo4j Java driver to 6.5.0.

## 3.1.0 (2026-03-31)

- License change: Neo2RDF has transitioned from GPL to Apache License 2.0.
- Updated Java dependencies to their latest versions, including Neo4j Java driver to 6.0.3.

## 3.0.0 (2026-02-13)

- Breaking change: Project has been upgraded and now requires Java 21 to run.
- New feature: Added support for Neo4j native vector datatypes. Vector properties (such as embeddings) can now be
  converted to RDF as either comma-separated string literals or structured RDF Collections.
- Updated Java dependencies to their latest versions, including Neo4j Java driver to 6.0.2.
- Fixed: Resolved a resource leak in CLI command to ensure database connections are properly closed after conversion.

## 2.1.0 (2025-02-07)

- New feature: Neo2RDF now uses the OpenCypher standard. While Neo2RDF deploys the Neo4j driver, it now may also work
  with other graph databases that support the Bolt protocol, such as Memgraph.

## 2.0.0 (2025-01-09)

- Refactoring: Replaced the record storage reader with the Java Neo4j driver to support databases that use
  the new Neo4j block storage format.
  - The block storage engine is not open source and therefore could not be used in the project.
  - The conversion procedure now requires a database URI, user, and password to access the database.

## 1.2.0 (2024-09-26)

- New feature: Option `--reifyRelationships` can now be used to disable the reification of Neo4j relationships
  altogether.

- New feature: Option `--relationshipTypeReificationBlacklist` can now be used to blacklist Neo4j relationship types
  which will thus not be reified in RDF.

- Updated Java dependencies to their latest versions, including Neo4j to 5.25.1

## 1.1.0 (2024-04-29)

- New feature: By default, each Neo4j relationship is now reified in RDF by a distinct blank node.
  Option `--reifyOnlyRelationshipsWithProperties` can be used to specify that only relationships with properties will be
  reified in RDF.
- Fixed: Added double quotes around `$@` in shell script to avoid re-splitting elements (
  cf. [SC2068](https://github.com/koalaman/shellcheck/wiki/SC2068))

## 1.0.0 (2024-01-25)

- Initial public release.