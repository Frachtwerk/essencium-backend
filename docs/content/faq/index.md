# FAQ

## `InaccessibleObjectException` when building

google-java-format, which Spotless runs during the build, uses internal compiler APIs of the JDK. Since JDK 17 these are [strongly encapsulated](https://docs.oracle.com/en/java/javase/21/migrate/migrating-jdk-8-later-jdk-releases.html#GUID-7BB28E4D-99B3-4078-BDC4-FC24180CE82B), so Maven needs explicit exports. This repository contains them in `.mvn/jvm.config`. If your own project formats with google-java-format and fails with `InaccessibleObjectException`, add the same file to its root:

```text
--add-exports jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.file=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.parser=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED
```
