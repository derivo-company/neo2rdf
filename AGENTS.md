# Neo2RDF development guide

Neo2RDF is a Java command line application that reads a Neo4j database over Bolt and writes RDF Turtle, either to a
file (`dump`) or as an HTTP stream (`server`). This file holds what you need to change, test and to release it. The
[README](README.md) is user documentation and ships inside the release zip; keep development notes here.

## Build and test

You need Java 25, Maven and a running Docker daemon. The tests start Neo4j (`neo4j:2026.01.4`, Community Edition)
with Testcontainers.

```bash
mvn clean package
```

This compiles, runs all tests and builds `target/neo2rdf-<version>.zip` with `neo2rdf.jar`, `neo2rdf.sh`,
`neo2rdf.bat`, README, CHANGELOG, LICENSE and VERSION.

`license-maven-plugin` adds the Apache license header to every Java file in `src/main` during `process-sources`.
Don't write or edit those headers by hand.

## Repository layout

- `conversion/cli/`: picocli commands. `ConversionOptions` holds the options shared by `dump` and `server`.
- `conversion/config/`: `ConversionConfig` and `ConversionConfigBuilder`. The same config can be read from a YAML
  file (`--config`), whose keys are the long option names.
- `conversion/` and `conversion/model/`: the mapping from Neo4j nodes, relationships and values to RDF statements.
- `util/`: the option enums (`ReificationVocabulary`, `SequenceConversionType`, `VectorConversionType`).
- `build-resources/`: start scripts, `CHANGELOG.md`, the VERSION template and the CLI manual generator.

## Adding or changing a CLI option

An option appears in 6 places. Commit `c224371` (`--sequenceConversionTypeBlacklist`) is a complete example.

1. the `@CommandLine.Option` field in `ConversionOptions`, with a description that names every allowed value
2. the field and getter in `ConversionConfig` and the setter in `ConversionConfigBuilder`
3. the builder call in `ConversionOptions.getConversionConfig()`
4. a test in `ConversionConfigurationTests` and the argument list in `TurtleConversionCLIWithParametersTest`
5. the CLI manual in the README (see below)
6. a bullet under `## Unreleased` in `build-resources/CHANGELOG.md`

## CLI manual in the README

The sections from `## Neo2RDF CLI Manual` to `## License` are generated from the picocli annotations. `mvn package`
writes man pages to `target/generated-docs`. Turning them into README text needs `man`, `col` and `envsubst`, so it
runs on Linux or WSL:

```bash
cd build-resources/generate-manual
./generated-manpages-txt.sh
```

Then, in `target/generated-docs/manual.txt`, remove the generation date and the line breaks the man conversion
inserts in the middle of sentences, and replace the README sections with it. Check the result with `git diff`.

## Code style

Write code that a colleague can understand and review without asking the author. Match the code around your change: the
builders, picocli options and enums above are the patterns to follow. Don't restyle code you don't otherwise change.

- Solve the cases that exist. No interface for a single implementation, no option nobody asked for.
- Use `record` for new immutable value types and `switch` over enums without a `default` branch, so the compiler
  reports a new enum value that isn't handled.
- Let errors surface. When you wrap a checked exception, say what failed and keep the cause:
  `throw new RuntimeException("Could not read config " + file, e)`. Never catch and ignore.
- Prefer a descriptive name or an extracted method over a comment. Comments say why, not what.
- Put a comment about a method in a `/** */` block or in the first line of its body, never as `//` above the
  signature. Write Javadoc only where the signature doesn't tell the contract.
- Plain ASCII in code, comments and logs. Log with tinylog (`org.tinylog.Logger`).
- Don't add a dependency when the JDK or an existing one does the job.

## Tests

Tests run a real Neo4j container through `RDFStoreTestExtension`: each test class loads a Cypher file from
`src/test/resources`, converts the database and queries the result with SPARQL in an in-memory RDF4J store. Don't
mock Neo4j or the converter. Assertions use JUnit `Assertions`.

Before the import, the extension parses every converted file with Apache Jena's strict parser. RDF4J both writes and
reads the Turtle, so only a second library catches output that RDF4J accepts but others reject.

Features that only Neo4j Enterprise supports, such as native vectors, get unit tests without a database (see
`VectorConversionUnitTest`), so running the tests never requires an Enterprise license.

`LocalTest` and `LocalExperiment` are `main()` classes for trying things against a local database. Maven doesn't run
them.

## Branches and commits

The project uses git-flow: features branch from `develop` as `feature/...`, releases merge into `master`. The remote
is called `github`.

Commit messages follow Conventional Commits (`feat:`, `fix:`, `docs:`, `build:`, `chore:`; `feat!:` for breaking
changes). Every change a user can notice gets a bullet under `## Unreleased` in `build-resources/CHANGELOG.md`,
written for users. Those bullets become the release notes.

## Releasing

A release is an annotated `vX.Y.Z` tag on `master`. Pushing it starts `.github/workflows/release.yml`, which builds
the zip and publishes it on the GitHub releases page, with the version's section of `build-resources/CHANGELOG.md` as
release notes. If that section is missing, the workflow shows a warning and the release body stays empty.
[scripts/release.sh](scripts/release.sh) does everything before the push.

Before you start, check:

- `develop` is checked out, clean and equal to `github/develop`
- the `## Unreleased` notes are complete and correct, since they become the tag message and release notes
- the CLI manual in the README matches the current options
- Docker is running

Pick the version from the `Unreleased` notes: a breaking change raises the major version, a new feature the minor
version, anything else the patch version.

```bash
scripts/release.sh 4.0.0
```

The script stops before changing anything if a check fails. It runs `mvn clean package -Drevision=4.0.0`, which
builds the new version without editing `pom.xml`, unpacks the zip and checks that `neo2rdf.sh --version` prints
`4.0.0`. Then it creates `release/v4.0.0`, sets the version in
`pom.xml`, renames `## Unreleased` to `## 4.0.0 (<date>)`, merges into `master`, tags with the changelog notes,
merges the tag into `develop`, deletes the release branch and asks before running
`git push github master develop v4.0.0`.

**Agents:** run `echo n | scripts/release.sh X.Y.Z`, so nothing is pushed. Then report the commits and the tag that
were created, the manual checks below, and the push command for the person to run.

### Manual checks before pushing

Use `target/neo2rdf-X.Y.Z.zip`, which the script built with the new version:

- `neo2rdf.bat --version` on Windows, since the script only runs `neo2rdf.sh`
- a `dump` against a real database, such as a local Neo4j or Aura
- if the required Java version changed: start it with the previous Java version and check that the error is readable
- if vector conversion changed: convert a native `vector(...)` property on Neo4j Enterprise or Aura

### Undo a release that isn't pushed

```bash
git checkout develop
git reset --hard github/develop
git branch -f master github/master
git tag -d v4.0.0
git branch -D release/v4.0.0   # only if the script stopped before deleting it
```
