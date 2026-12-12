# Lab-06 notes

Fill this file in while you work. The grader reads it.

## Bugs found in `src/main` (Tasks 1 to 5)

Do not fix them yet: write down the class, what you expected and what happened. The challenge is where you fix bugs.

-

## Task 3: the strict-stubs failure

Paste the `UnnecessaryStubbingException` message here, then say how you fixed the test.

```text
UnnecessaryStubbingException:
Unnecessary stubbings detected.
Clean & maintainable test code requires zero unnecessary code.
Following stubbings are unnecessary:
1. -> at edu.itc.shop.service.ProductServiceTest
   .demonstratesUnnecessaryStubbing(ProductServiceTest.java:197)
```

### After the fix

I removed the unused stub and temporary demonstration test.

Mockito strict stubs helps keep tests clean by detecting unused stubbing.

```

## Task 4: how long do the tests take?

| Test class | Kind | Time |
|------------|------|------|
| MoneyTest | unit | |
| ProductControllerTest | web slice | |
| ProductRepositoryTest | JPA slice | |
| JwtFilterTest | web slice with security | |

## Task 5: coverage

Line coverage of the whole project: ... %

The three classes with the lowest coverage:

1.
2.
3.

## Other observations

-
