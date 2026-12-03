# Releasing

Artifacts are published to Maven Central under `io.github.teddko` (`glass-engine`, `hig-tokens`, `hig-icons`, `hig-components`).

## One-time setup

1. Create an account at https://central.sonatype.com (sign in with GitHub).
2. Register the namespace `io.github.teddko` under "Namespaces". Verification via GitHub: create a public repository named with the verification key shown by the portal, then click "Verify Namespace".
3. Generate a user token under "View Account" -> "Generate User Token". The token username and password map to `mavenCentralUsername` and `mavenCentralPassword`.
4. Create a GPG key and publish its public part:

   ```sh
   gpg --full-generate-key
   gpg --list-secret-keys --keyid-format long
   gpg --keyserver keyserver.ubuntu.com --send-keys <KEY_ID>
   ```

5. Export the private key as one line without the header and footer lines:

   ```sh
   gpg --export-secret-keys --armor <KEY_ID> | grep -v '^-----' | tr -d '\n'
   ```

6. Add these GitHub repository secrets (Settings -> Secrets and variables -> Actions):

   | Secret | Value |
   |---|---|
   | `MAVEN_CENTRAL_USERNAME` | Portal token username |
   | `MAVEN_CENTRAL_PASSWORD` | Portal token password |
   | `SIGNING_IN_MEMORY_KEY` | One-line private key from step 5 |
   | `SIGNING_IN_MEMORY_KEY_ID` | Last 8 characters of the key id |
   | `SIGNING_IN_MEMORY_KEY_PASSWORD` | Key passphrase |

## Release

1. Set `VERSION_NAME` in `gradle.properties` and commit.
2. Tag and push:

   ```sh
   git tag v0.1.0
   git push origin v0.1.0
   ```

3. The `Publish` workflow runs `./gradlew publishAndReleaseToMavenCentral --no-configuration-cache` on macOS (iOS targets require it).

## Local publishing

```sh
./gradlew publishToMavenLocal
```

Artifacts land in `~/.m2/repository/io/github/teddko/`. Signing is skipped when `signingInMemoryKey` is not set.
