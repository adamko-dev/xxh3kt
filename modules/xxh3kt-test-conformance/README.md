# Conformance tests

Compares checksums with outputs of the reference `xxhsum` CLI stored in `xxhsum-outputs.txt`, on every target

`xxhsum` is not needed to run the tests

Outputs can only be generated on the JVM

After adding test cases, generate the missing outputs, then commit the updated file

```shell
./gradlew :modules:xxh3kt-test-conformance:jvmTest -Pxxhsum.regenerate
```

Use `-Pxxhsum.path=/path/to/xxhsum` if `xxhsum` is not on the `PATH`
