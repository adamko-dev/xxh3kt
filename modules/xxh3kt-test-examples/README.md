# Example tests

Runs the examples in `README.md` and `docs/best-practices.md`. The docs are the only copy: `generateReadMeExamples` and `generateDocExamples` generate a Kotlin file from each ` ```kotlin ` block into the test source set

Each block must be a complete program with a `main` function. The tests check it prints what the `// <output>` comment after each `println` says
