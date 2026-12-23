# Maven repeats a request which Central refuses with 429 or 503 four times

**Status:** decided by the maintainer, 2026-12-21. The entry gets its number when it moves into
`DECISIONS.md`.

**What.** `.mvn/maven.config` sets `aether.connector.http.retryHandler.count` and
`aether.transport.http.retryHandler.count` to `4`. So the resolver repeats one refused request at
most four times instead of twice, in Maven 3.9 and in Maven 3.10. The pause before each repeat stays
as it was: as long as `Retry-After` asks, up to 35 minutes, and n times 15 seconds without the
header.

**Why.** A build which runs into the block of Maven Central should wait it out and go on, not fail.
With two repeats, a second block during the same request ended the build. Each repeat costs only
time, and a build which still fails after four repeats has met more than an hour and a half of
blocks. The other VanillaBP repositories use the same values.

**What this replaces.** Decision 19 in the decision log of the Business Cockpit extension for
Camunda 7 names `2` in its table and says that the resolver "repeats a request at most twice". Both
are superseded by this entry. The rest of decision 19 still holds. The entry itself is not edited
until this one gets its number. The extensions for Operaton and CIB seven get this file through
their sync, and their decision 1 makes the decisions of the Camunda 7 extension apply there.
