# gen

**The code generator that produces luvml's machine-generated DSL classes — `luvml.E` (HTML elements) and `luvml.A` (HTML attributes) — from a maintained specification, using JavaPoet.**

**You do not need this to use luvml.** It is the tool its maintainers run. To write HTML in Java, go to [luvml](https://github.com/luvml/luvml).

```java
// every function here is generated: one from luvml.E, four from luvml.A
input(typeEmail(), required(), ariaLabel("Your e-mail"), autocomplete("email"))
```

**Requires:** JDK 21+ · depends on [luvx-base](https://github.com/luvml/luvx-base) and [luvml](https://github.com/luvml/luvml). The generator runs from a checkout, not from a jar. `io.github.luvml:gen:2.0` on Maven Central is the state that made luvml 2.0; the generator of the current luvml is the one in this repository.

## What it does

`luvml`'s element and attribute factory methods (`div()`, `href()`, and hundreds more) are not hand-written — they're generated from tables of HTML element/attribute metadata (content categories, display types, allowed contexts, etc.), so the whole surface can be regenerated consistently rather than maintained by hand one method at a time. The tables themselves are ordinary classes in luvml: `HtmlElementData`, `HtmlAttributeData` and `StandardAttributeRows`, which lists the attributes of the HTML standard and of WAI-ARIA 1.2.

- **`HtmlElementsGenerator`** — generates `luvml.E`, one static factory method per HTML element.
- **`HtmlAttributesGenerator`** — generates `luvml.A`: a static factory method per HTML attribute, with the forms its type calls for (a `boolean` for a boolean attribute, a helper per value for the common enumerated ones) and the event listeners (`onclick`, `oninput`, ...).
- **`SnakeCaseAliases`** — adds the snake_case spelling of every hyphenated attribute (`aria_label` beside `ariaLabel`).
- **`CodeGenerator`** — runs both and writes the result into the `luvml` module's source tree.

## Running it

This is a development tool for maintaining luvml itself, not a runtime dependency of anything built with luvml.

```bash
mvn compile exec:java -Dexec.mainClass=luvml.gen.CodeGenerator
```

It writes into `../luvml/src/main/java/luvml`, i.e. it expects to be run from a checkout laid out as a sibling of the `luvml` module (as in the [luvml org](https://github.com/luvml)'s repo layout).

Its pom takes luvx-base and luvml at its own version. Before running it, give the three checkouts the same version and install luvx-base and luvml (`mvn install`), then generate and build luvml again. An attribute is added by adding its row to luvml's table and running the generator.

## Related Projects

- **[luvml](https://github.com/luvml/luvml)** — the library whose `E`/`A` classes this generates
- **[luvjfx-gen](https://github.com/luvml/luvjfx-gen)** — the equivalent generator for [luvjfx](https://github.com/luvml/luvjfx), reflecting over the JavaFX API instead of a hand-maintained HTML spec

## License

Apache License 2.0 — see [LICENSE](LICENSE).
