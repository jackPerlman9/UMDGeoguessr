# Kotlin syntax review and explicit getter conversion

## Changes implemented

All custom property accessor blocks were removed from application code. GameModel uses private backing fields plus named getter methods; preferences expose ordinary get/set methods through their interface; RoundState uses isComplete/getCurrent/getTotalPoints; GeoApplication and BaseActivity expose named access methods. Their callers and regression tests were updated together. Ordinary data-class constructor fields remain, as data classes are explicitly taught in Kotlin Basics slide 49.

Other shorthand removed during this review:

- Restricted property setters (`private set`): replaced with private fields and named methods.
- Singleton `object` declarations: Campus, Scoring, and ServiceFactory now use class companion objects, following Mortgage's shared/static syntax.
- Round data-class `copy`: replaced with an explicit constructor preserving challenges/results/pin.
- Elvis `?:` expressions: replaced with explicit null guards or if/else expressions.
- `::property.isInitialized` reflection checks: replaced with an explicit screenReady Boolean.
- Stream `use` scope functions: replaced with a readAndClose method containing try/finally, preserving closure on errors.
- Single-expression custom getters: replaced with regular method bodies and return statements.

The existing user edit to otherChallenges.shuffle() was preserved.

## Remaining language constructs, with teaching status

- Classes, private fields, named functions, constructors, init, val/var and inferred types: Kotlin Basics. The explicit getter organization follows Mortgage getters such as getAmount/getYears.
- Enums (`Difficulty`, `.name`, `.ordinal`, `.entries`): standard Kotlin fixed-choice support; the extracted slides did not establish these exact APIs as taught. They retain the existing EASY/MEDIUM/HARD values used in Firebase and preferences.
- Data classes: Kotlin Basics slide 49. The current source does not rely on generated copy for round changes.
- Interfaces, inheritance, overrides, inner handler classes: Kotlin Basics and the listener examples. Named GameHandler/ButtonHandler/MapHandler/PhotoHandler classes remain.
- Companion objects: Mortgage's shared model and preference-key examples. These replace the former singleton object utility syntax.
- Nullable types and !!: explicitly covered under Kotlin nullability. Safe calls (`?.`) remain as a standard nullable-call variation; that exact spelling was not established as explicitly taught by the extracted slides. They protect absent model/map/result values. It is not a custom getter or an observer mechanism.
- Functional-interface lambdas: explicitly discussed in Tic Tac Toe slides 46 onward and used in ServerTask. Kotlin's `fun interface` keyword in ServiceListeners/Subscription marks that single-method interface; the keyword itself is an extension beyond the literal slide declarations. Controllers use named handlers. This remaining syntax is deliberately identified rather than claimed as shown verbatim in class.
- Loops, ranges, lists/ArrayList, arrays, indexing, when, and if/else: Kotlin Basics and the game examples. withIndex/destructuring, list addition, collection sorting/shuffling, and orEmpty are standard library conveniences beyond the specific basic examples, and remain in a few places; they do not define custom storage or event frameworks.
- try/catch/finally and throwing exceptions: Kotlin Basics. Standard validation functions require/requireNotNull and numeric helpers are library calls, not additional control-flow syntax; their exact helper APIs are beyond the demonstrated examples.
- `SomeActivity::class.java`: required class reference for the explicit Intent pattern used by Mortgage. Remaining `get()` calls from Firebase are SDK operations, not property accessor definitions.
- ByteArray, generic listener types, Bitmap/Uri/streams, Handler/Looper, JPEG/EXIF APIs: supporting data and Android APIs for image upload. Arrays/generics and Bitmap/Uri are introduced by the course, but the full bounded image-processing pipeline is an extension.

## Scope and compatibility

This is an inventory of the distinctive hand-written application syntax, not a claim that every SDK API or every game-specific line is in the slides. Exact classroom-only API coverage would conflict with the working photo-sharing pipeline and the rubric's new-component requirement. Remaining differences above are explicit so the group can discuss them with the instructor without discovering them one at a time.

Firestore/Storage/Auth, preferences/JSON keys, application ID, Maps credentials, result IDs, and recorded scores were preserved. The interface changes affect Kotlin callers, not stored data. The app's lifecycle, callbacks, round completion, and getter/setter behavior are exercised by the device regression suite. No cloud writes or rules changes were made for this review.

## Validation

Build, 32 Android device tests, and lint passed. Lint has zero errors and 17 warnings. The existing live smoke script checks Firebase browsing, difficulty handlers, map pin selection, local validation, and the system picker without cloud writes. See TESTING.md for the previous test scope and validation/getter-tests.xml for the current regression record.
