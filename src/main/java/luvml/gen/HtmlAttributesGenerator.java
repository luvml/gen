package luvml.gen;

import com.squareup.javapoet.*;
import luvml.*;

import javax.lang.model.element.Modifier;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static luvml.AttributeType.*;

/**
 * Generates static factory methods for all HTML attributes as class A for compact usage.
 * 
 * DESIGN DECISIONS FOR CLEAN CODE GENERATION:
 * 
 * 1. **Compact Class Name**: 
 *    - Generates class 'A' instead of 'HtmlAttributes' for very compact syntax
 *    - Enables usage like A.id("test"), A.className("btn"), A.href("/link")
 *    - Reduces ambiguity when multiple similarly named functions exist
 * 
 * 2. **Static Imports for Reduced Boilerplate**: 
 *    - Uses static imports for all enum types (AttributeCategory.*, AttributeType.*, etc.)
 *    - This reduces verbose enum references from "AttributeCategory.GLOBAL" to just "GLOBAL"
 *    - Makes generated DSL code much cleaner and more readable
 *    - Pattern: import static luvml.AttributeCategory.*; import static luvml.AttributeType.*; etc.
 * 
 * 3. **Clean DSL Pattern**:
 *    - Generated methods follow pattern: id(value) -> Set.of(GLOBAL), STRING, UNIVERSAL
 *    - No verbose class prefixes in the actual method calls
 *    - Maintains readability while preserving all metadata
 * 
 * 4. **JavaPoet Code Generation Strategy**:
 *    - All metadata is centralized in HtmlAttributeData (no duplication)
 *    - Static imports reduce token count and visual noise
 *    - Generated code matches hand-written code quality standards
 * 
 * 5. **Attribute Type Handling**:
 *    - STRING attributes: simple string parameter
 *    - BOOLEAN attributes: boolean parameter (creates BooleanAttribute)
 *    - ENUM attributes: factory methods for each enum value (type-safe)
 *    - Other types: string parameter (extensible for future validation)
 * 
 * 6. **Reserved Keywords & Naming**:
 *    - Primary: classAttr(), forAttr() (clear, explicit)
 *    - Secondary: class_(), for_() (shorter alternatives)
 *    - Enum factory methods: target_blank(), dir_ltr() (type-safe, concise)
 * 
 * IMPORTANT: When modifying this generator, preserve the static import pattern
 * and clean enum reference style demonstrated in the generated A.java
 * 
 * TO RUN THIS GENERATOR:
 * 1. From xyz-jphil-luvml-gen directory: mvn compile exec:java -Dexec.mainClass="luvml.gen.HtmlAttributesGenerator"
 * 2. Or use the test script: cd test-scripts && jbang RunAttributeGenerator.java
 * 3. Ensure xyz-jphil-luvml project is compiled first for dependencies
 */
public class HtmlAttributesGenerator {
    
    // Reserved keyword mappings: attribute name -> [primary method, secondary method]
    private static final Map<String, String[]> RESERVED_KEYWORDS = Map.of(
        "class", new String[]{"classAttr", "class_"},
        "for", new String[]{"forAttr", "for_"},
        "name", new String[]{"name", "name_"},
        // Inside an enum that implements luvs CssClass these four are hidden by its pseudo-class methods
        // (checked(), disabled(), required(), placeholder()), exactly as name is hidden by Enum.name(). Same escape: _.
        "checked", new String[]{"checked", "checked_"},
        "disabled", new String[]{"disabled", "disabled_"},
        "required", new String[]{"required", "required_"},
        "placeholder", new String[]{"placeholder", "placeholder_"},
        "switch", new String[]{"switchAttr", "switch_"}
    );
    
    // Track generated convenience methods for enum attributes
    private final java.util.Set<String> generatedConvenienceMethods = new java.util.HashSet<>();
    
    public static void main(String[] args) throws IOException {
        System.out.println("Generating HTML attributes DSL...");
        var generator = new HtmlAttributesGenerator();
        var targetDir = Paths.get("../luvml/src/main/java/luvml");
        generator.generateTo(targetDir);
        System.out.println("Generated A.java successfully!");
    }
    
    public void generateTo(Path targetDir) throws IOException {
        generateHtmlAttributes(targetDir);
    }
    
    /**
     * Generates A class with static factory methods for all HTML attributes.
     */
    private void generateHtmlAttributes(Path targetDir) throws IOException {
        var classBuilder = TypeSpec.classBuilder("A")
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            
            // Private constructor
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PRIVATE)
                .addStatement("// Utility class")
                .build())

            // Utility method for string attributes (lightweight)
            .addMethod(MethodSpec.methodBuilder("stringAttribute")
                .addModifiers(Modifier.STATIC)
                .returns(HtmlAttribute.class)
                .addParameter(String.class, "name")
                .addParameter(String.class, "value")
                .addStatement("return new $T(name, value)", HtmlAttribute.class)
                .build())

            // Utility method for scoped string attributes (for conflicting names)
            .addMethod(MethodSpec.methodBuilder("scopedStringAttribute")
                .addModifiers(Modifier.STATIC)
                .returns(ScopedHtmlAttribute.class)
                .addParameter(String.class, "name")
                .addParameter(String.class, "value")
                .addParameter(AttributeScope.class, "scope")
                .addStatement("return new $T(name, value, scope)", ScopedHtmlAttribute.class)
                .build())

            // Utility method for boolean attributes (lightweight)
            .addMethod(MethodSpec.methodBuilder("booleanAttribute")
                .addModifiers(Modifier.STATIC)
                .returns(BooleanAttribute.class)
                .addParameter(String.class, "name")
                .addParameter(boolean.class, "present")
                .addStatement("return new $T(name, present)", BooleanAttribute.class)
                .build())

            // Utility method for enum attributes (lightweight)
            .addMethod(MethodSpec.methodBuilder("enumAttribute")
                .addModifiers(Modifier.STATIC)
                .returns(EnumAttribute.class)
                .addParameter(String.class, "name")
                .addParameter(String.class, "value")
                .addStatement("return new $T(name, value)", EnumAttribute.class)
                .build())

            // Utility method for scoped enum attributes (for conflicting names)
            .addMethod(MethodSpec.methodBuilder("scopedEnumAttribute")
                .addModifiers(Modifier.STATIC)
                .returns(ScopedEnumAttribute.class)
                .addParameter(String.class, "name")
                .addParameter(String.class, "value")
                .addParameter(AttributeScope.class, "scope")
                .addStatement("return new $T(name, value, scope)", ScopedEnumAttribute.class)
                .build());
        
        var deprecatedBuilder = TypeSpec.classBuilder("A")
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addJavadoc("Obsolete HTML presentational attributes (replaced by CSS), for legacy markup such as HTML email.\n"
                + "They are kept out of {@link luvml.A} because their names clash with luvs CSS properties\n"
                + "({@code color(..)}, {@code border(..)}) in any file that imports both.\n")
            .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).build());

        // Track generated method signatures to prevent duplicates
        var generatedMethods = new java.util.HashSet<String>();
        
        // Clear convenience methods tracker for this generation run
        generatedConvenienceMethods.clear();
        
        // Generate static factory methods for all attributes (using list to include duplicates)
        for (var attribute : HtmlAttributeData.ALL_ATTRIBUTES_LIST) {
            var attrName = attribute.attribute();
            var type = attribute.type();
            var scope = attribute.scope().toString();  // Clean enum name due to static import

            // Skip the data-* template (data(name, value) is a special method)
            if (attrName.contains("*")) {
                continue;
            }

            // Event attributes become listeners, not text: onclick(() -> count++), oninput(e -> text = e.value()).
            // JavaScript text in an attribute stays possible as attr("onclick", "..."). Markup renderers never see a
            // listener (see luvx.Behavior_I); luvtea attaches it in the browser.
            if (attrName.startsWith("on")) {
                if (attribute.categories().contains(AttributeCategory.EVENT) && generatedMethods.add(attrName + "(Runnable)")) {
                    var event = attrName.substring(2);
                    classBuilder.addMethod(MethodSpec.methodBuilder(attrName)
                        .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                        .addJavadoc("Runs {@code handler} on each $L event (in the browser, through luvtea).\n", event)
                        .returns(ClassName.get("luvml", "Listener"))
                        .addParameter(Runnable.class, "handler")
                        .addStatement("return $T.of($S, handler)", ClassName.get("luvml", "Listener"), event)
                        .build());
                    classBuilder.addMethod(MethodSpec.methodBuilder(attrName)
                        .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                        .addJavadoc("Runs {@code handler} on each $L event, with the event: {@code e.value()}, {@code e.key()} ...\n", event)
                        .returns(ClassName.get("luvml", "Listener"))
                        .addParameter(ParameterizedTypeName.get(ClassName.get(java.util.function.Consumer.class), ClassName.get("luvml", "DomEvent")), "handler")
                        .addStatement("return $T.of($S, handler)", ClassName.get("luvml", "Listener"), event)
                        .build());
                }
                continue;
            }

            // Obsolete presentational attributes (color, border, bgcolor, ...) do not go in A: their names clash
            // with luvs CSS properties (color(..), border(..)) in any file that imports both. They go in
            // luvml.legacy.A, which has to be imported on purpose. A name that also has a current meaning
            // (size on form controls) stays in A under that meaning only.
            if (attribute.categories().contains(luvml.AttributeCategory.DEPRECATED)) {
                boolean alsoCurrent = HtmlAttributeData.ALL_ATTRIBUTES_LIST.stream()
                    .anyMatch(o -> o.attribute().equals(attrName) && !o.categories().contains(luvml.AttributeCategory.DEPRECATED));
                if (!alsoCurrent) {
                    deprecatedBuilder.addMethod(MethodSpec.methodBuilder(toValidJavaMethodName(attrName))
                        .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                        .addJavadoc(attribute.description() + ".\n")
                        .returns(HtmlAttribute.class)
                        .addParameter(String.class, "value")
                        .addStatement("return new $T($S, value)", HtmlAttribute.class, attrName)
                        .build());
                }
                continue;
            }

            // Handle reserved keywords with multiple method names
            String[] methodNames;
            if (RESERVED_KEYWORDS.containsKey(attrName)) {
                methodNames = RESERVED_KEYWORDS.get(attrName);
            } else {
                methodNames = new String[]{toMethodName(attrName)};
            }

            // Generate methods for each method name (primary and secondary)
            for (var methodName : methodNames) {
                if (type == BOOLEAN) {
                    // Boolean attribute - parameterless version (true)
                    var signature1 = methodName + "()";
                    if (!generatedMethods.contains(signature1)) {
                        generatedMethods.add(signature1);
                        classBuilder.addMethod(MethodSpec.methodBuilder(methodName)
                            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                            .returns(BooleanAttribute.class)
                            .addStatement("return booleanAttribute($S, true)", attrName)
                            .build());
                    }

                    // Boolean attribute - with parameter
                    var signature2 = methodName + "(boolean)";
                    if (!generatedMethods.contains(signature2)) {
                        generatedMethods.add(signature2);
                        classBuilder.addMethod(MethodSpec.methodBuilder(methodName)
                            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                            .returns(BooleanAttribute.class)
                            .addParameter(boolean.class, "value")
                            .addStatement("return booleanAttribute($S, value)", attrName)
                            .build());
                    }

                } else if (type == ENUM) {
                    // For enum attributes, generate factory methods for each enum value
                    generateEnumFactoryMethods(classBuilder, attrName, attribute.enumValues(),
                        attribute.scope());
                    
                    // Generate generic method for custom values
                    // For conflicting attributes (type, size), use scoped method names and ScopedHtmlAttribute
                    // For non-conflicting attributes, use simple method names and regular EnumAttribute
                    var conflictingAttributes = Set.of("type", "size");
                    
                    if (conflictingAttributes.contains(methodName)) {
                        var scopedMethodName = getScopedMethodName(methodName, attribute.scope());
                        var signature = scopedMethodName + "(String)";
                        if (!generatedMethods.contains(signature)) {
                            generatedMethods.add(signature);
                            classBuilder.addMethod(MethodSpec.methodBuilder(scopedMethodName)
                                .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                                .returns(ScopedEnumAttribute.class)
                                .addParameter(String.class, "value")
                                .addStatement("return scopedEnumAttribute($S, value, $L)", attrName, scope)
                                .build());
                        }
                    } else {
                        var signature = methodName + "(String)";
                        if (!generatedMethods.contains(signature)) {
                            generatedMethods.add(signature);
                            classBuilder.addMethod(MethodSpec.methodBuilder(methodName)
                                .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                                .returns(EnumAttribute.class)
                                .addParameter(String.class, "value")
                                .addStatement("return enumAttribute($S, value)", attrName)
                                .build());
                        }
                    }

                    // "true"/"false" attributes (spellcheck, draggable, aria-hidden) look boolean but are not: false must be
                    // written out, since an absent one means the browser's default. spellcheck(false) gives spellcheck="false".
                    // Also when true and false are two of several values: ariaExpanded(true), ariaCurrent(false), contenteditable(true).
                    if (hasTrueAndFalse(attribute.enumValues()) && generatedMethods.add(methodName + "(boolean)")) {
                        classBuilder.addMethod(MethodSpec.methodBuilder(methodName)
                            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                            .returns(EnumAttribute.class)
                            .addParameter(boolean.class, "value")
                            .addStatement("return enumAttribute($S, String.valueOf(value))", attrName)
                            .build());
                    }

                } else {
                    // String or other types - generate ONLY ONCE per method name
                    var signature = methodName + "(String)";
                    if (!generatedMethods.contains(signature)) {
                        generatedMethods.add(signature);
                        classBuilder.addMethod(MethodSpec.methodBuilder(methodName)
                            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                            .returns(HtmlAttribute.class)
                            .addParameter(String.class, "value")
                            .addStatement("return stringAttribute($S, value)", attrName)
                            .build());
                    }
                }
            }
        }
        
        // Add special methods for common patterns
        addSpecialMethods(classBuilder);
        SnakeCaseAliases.addTo(classBuilder, name -> generatedConvenienceMethods.contains(name + "()"));
        
        JavaFile.builder("luvml", classBuilder.build())
            .addStaticImport(AttributeCategory.class, "*")
            .addStaticImport(AttributeType.class, "*") 
            .addStaticImport(AttributeScope.class, "*")
            .build()
            .writeTo(targetDir.getParent());

        JavaFile.builder("luvml.legacy", deprecatedBuilder.build())
            .build()
            .writeTo(targetDir.getParent());
    }
    
    /**
     * Generate factory methods for each enum value of an enum attribute.
     * Example: for target attribute with values [_blank, _self], generates target_blank(), target_self()
     */
    private void generateEnumFactoryMethods(TypeSpec.Builder classBuilder, String attrName,
                                          Set<String> enumValues, AttributeScope attributeScope) {
        // Generate specific factory methods for each enum value (sorted: Set.of order changes from run to run)
        for (var enumValue : new java.util.TreeSet<>(enumValues)) {
            var methodName = toValidJavaMethodName(attrName + "_" + enumValue);
            classBuilder.addMethod(MethodSpec.methodBuilder(methodName)
                .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                .returns(EnumAttribute.class)
                .addStatement("return enumAttribute($S, $S)", attrName, enumValue)
                .build());
        }

        // Generate convenience method ONLY for non-conflicting attributes
        // For conflicting attributes (type, size), use type(String) + type_enumValue() pattern
        var baseMethodName = toValidJavaMethodName(attrName);
        var conflictingAttributes = Set.of("type", "size");

        var defaultValue = getDefaultEnumValue(attrName, enumValues);
        if (!conflictingAttributes.contains(baseMethodName) && defaultValue != null) {
            var convenienceSignature = baseMethodName + "()";
            if (!generatedConvenienceMethods.contains(convenienceSignature)) {
                generatedConvenienceMethods.add(convenienceSignature);
                classBuilder.addMethod(MethodSpec.methodBuilder(baseMethodName)
                    .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                    .returns(EnumAttribute.class)
                    .addStatement("return enumAttribute($S, $S)", attrName, defaultValue)
                    .build());
            }
        }
    }
    
    /**
     * Get sensible default value for enum attributes.
     */
    private static boolean isTrueFalse(Set<String> enumValues) {
        return enumValues.size() == 2 && hasTrueAndFalse(enumValues);
    }

    private static boolean hasTrueAndFalse(Set<String> enumValues) {
        return enumValues.contains("true") && enumValues.contains("false");
    }

    private String getDefaultEnumValue(String attrName, Set<String> enumValues) {
        // spellcheck(), draggable(), ariaHidden() read as "turn it on", as they did when they were (wrongly) boolean
        if (isTrueFalse(enumValues)) return "true";

        // Any other enum attribute added after 2.5 gets a no-argument form only where HTML itself gives the bare
        // attribute a meaning (popover = popover="auto"). An arbitrary pick (ariaSort() meaning "ascending") is a trap.
        if (!SHIPPED_WITH_NO_ARG_FORM.contains(attrName)) return BARE_ATTRIBUTE_MEANS.get(attrName);

        // For tri-state ARIA attributes (true/false/undefined), default to "false" (safest)
        if (enumValues.contains("true") && enumValues.contains("false") && enumValues.contains("undefined")) {
            return "false";
        }
        
        // For boolean-like enums, prefer "false" or "no" over "true" or "yes" (safer default)
        if (enumValues.contains("false")) return "false";
        if (enumValues.contains("no")) return "no";
        if (enumValues.contains("off")) return "off";
        
        // For target attribute, default to "_self" (most common, safest)
        if (attrName.equals("target") && enumValues.contains("_self")) {
            return "_self";
        }
        
        // For dir attribute, default to "ltr" (most common)
        if (attrName.equals("dir") && enumValues.contains("ltr")) {
            return "ltr";
        }
        
        // For contenteditable, default to "false" (safer)
        if (attrName.equals("contenteditable") && enumValues.contains("false")) {
            return "false";
        }
        
        // For crossorigin, default to "anonymous" (most common)
        // crossorigin() is the bare attribute, crossorigin="": the same "anonymous" state, and what a coding agent means by it
        if (attrName.equals("crossorigin")) {
            return "";
        }
        
        // For preload, default to "metadata" (balanced default)
        if (attrName.equals("preload") && enumValues.contains("metadata")) {
            return "metadata";
        }
        
        // For method, default to "get" (most common)
        if (attrName.equals("method") && enumValues.contains("get")) {
            return "get";
        }
        
        // The values below used to be "the first value in the set". The sets are Set.of(...), whose iteration order
        // changes from one JVM run to the next, so each regeneration could change what these methods return.
        // Pinned to what luvml 2.5 shipped, so that no release changes them by accident.
        var pinned = PINNED_DEFAULTS.get(attrName);
        if (pinned != null && enumValues.contains(pinned)) return pinned;

        // A new attribute: the alphabetically first value, the same on every run.
        return new java.util.TreeSet<>(enumValues).first();
    }

    private static final Set<String> SHIPPED_WITH_NO_ARG_FORM = Set.of("aria-expanded", "aria-hidden", "autocomplete", "contenteditable", "crossorigin",
        "dir", "draggable", "enctype", "formenctype", "formmethod", "kind", "method", "preload", "referrerpolicy", "rel", "scope", "shape", "spellcheck",
        "target", "translate", "wrap");

    // An empty value means the same as the named state ("auto" for popover), so the no-argument form writes it empty, as a coding agent expects
    private static final Map<String, String> BARE_ATTRIBUTE_MEANS = Map.of("popover", "");

    private static final Map<String, String> PINNED_DEFAULTS = Map.of(
        "enctype", "multipart/form-data",
        "formenctype", "multipart/form-data",
        "formmethod", "post",
        "kind", "chapters",
        "referrerpolicy", "strict-origin-when-cross-origin",
        "rel", "canonical",
        "scope", "row",
        "shape", "default",
        "wrap", "hard");
    
    private void addFragmentPassedAsTextCatch(TypeSpec.Builder classBuilder, String name, String delegateInC) {
        classBuilder.addMethod(MethodSpec.methodBuilder(name)
            .addAnnotation(AnnotationSpec.builder(Deprecated.class).addMember("forRemoval", "true").build())
            .addJavadoc("Not text: a fragment cannot be a class name or a style. Exists so this mistake fails to compile.\n")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(ClassName.get("luvml", "FragmentPassedAsText"))
            .addParameter(ParameterizedTypeName.get(ClassName.get("luvx", "Frag_I"), WildcardTypeName.subtypeOf(Object.class)), "fragment")
            .addParameter(ArrayTypeName.of(CharSequence.class), "more")
            .varargs()
            .addStatement("return $T.$L(fragment, more)", ClassName.get("luvml", "C"), delegateInC)
            .build());
    }

    /**
     * Add special convenience methods for common attribute patterns.
     */
    private void addSpecialMethods(TypeSpec.Builder classBuilder) {
        // Any attribute by name, for the ones A has no factory for: attr("crossorigin", ""), attr("hx-get", "/x").
        // It is the name an AI guesses first; C.strAttr is the same thing.
        classBuilder.addMethod(MethodSpec.methodBuilder("attr")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(HtmlAttribute.class)
            .addParameter(String.class, "name")
            .addParameter(String.class, "value")
            .addStatement("return stringAttribute(name, value)")
            .build());

        // The type attribute with any value; the generated typeX() helpers cover only the input types.
        classBuilder.addMethod(MethodSpec.methodBuilder("type")
            .addJavadoc("The type attribute with any value: {@code script(type(\"module\"))}, {@code script(type(\"application/json\"), json)}.\n")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(HtmlAttribute.class)
            .addParameter(String.class, "value")
            .addStatement("return stringAttribute(\"type\", value)")
            .build());

        // Behaviors (luvx.Behavior_I): attributes with no markup, alive only in the browser through luvtea.
        var listener = ClassName.get("luvml", "Listener");
        var domEvent = ClassName.get("luvml", "DomEvent");
        classBuilder.addMethod(MethodSpec.methodBuilder("on")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .addJavadoc("A listener for any event by name, for one without its own function: {@code on(\"fullscreenchange\", () -> ...)}.\n")
            .returns(listener)
            .addParameter(String.class, "event")
            .addParameter(Runnable.class, "handler")
            .addStatement("return $T.of(event, handler)", listener)
            .build());
        classBuilder.addMethod(MethodSpec.methodBuilder("on")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .addJavadoc("A listener for any event by name, with the event.\n")
            .returns(listener)
            .addParameter(String.class, "event")
            .addParameter(ParameterizedTypeName.get(ClassName.get(java.util.function.Consumer.class), domEvent), "handler")
            .addStatement("return $T.of(event, handler)", listener)
            .build());
        classBuilder.addMethod(MethodSpec.methodBuilder("ref")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .addJavadoc("Fills {@code ref} with this element after every render: {@code textarea(ref(keys))}, then {@code keys.get()}.\n")
            .returns(ClassName.get("luvml", "RefAttr"))
            .addParameter(ParameterizedTypeName.get(ClassName.get("luvml", "Ref"), WildcardTypeName.subtypeOf(Object.class)), "ref")
            .addStatement("return new $T(ref)", ClassName.get("luvml", "RefAttr"))
            .build());
        // domProp, not prop: luvs.P.prop(name, value) is the CSS escape hatch, and files import luvml.A.* with luvs.P.*,
        // where a prop(String, String) here would win over it silently (String is more specific than CharSequence).
        for (var type : new TypeName[]{ClassName.get(String.class), TypeName.BOOLEAN, TypeName.DOUBLE}) {
            classBuilder.addMethod(MethodSpec.methodBuilder("domProp")
                .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                .addJavadoc("Sets a DOM property that has no attribute on the live element: {@code domProp(\"indeterminate\", true)}.\n")
                .returns(ClassName.get("luvml", "Prop"))
                .addParameter(String.class, "property")
                .addParameter(type, "value")
                .addStatement("return new $T(property, value)", ClassName.get("luvml", "Prop"))
                .build());
        }

        // Delegation to C.java for class attribute (CharSequence support for CSS DSL)
        classBuilder.addMethod(MethodSpec.methodBuilder("class_")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(HtmlAttribute.class)
            .addParameter(ArrayTypeName.of(CharSequence.class), "classNames")
            .varargs()
            .addStatement("return $T.class_(classNames)", ClassName.get("luvml", "C"))
            .build());

        classBuilder.addMethod(MethodSpec.methodBuilder("classAttr")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(HtmlAttribute.class)
            .addParameter(ArrayTypeName.of(CharSequence.class), "classNames")
            .varargs()
            .addStatement("return $T.classAttr(classNames)", ClassName.get("luvml", "C"))
            .build());

        // style attribute: only styleAttr. "style" is the <style> element (attributes named like elements get Attr).
        classBuilder.addMethod(MethodSpec.methodBuilder("styleAttr")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(HtmlAttribute.class)
            .addParameter(ArrayTypeName.of(CharSequence.class), "cssDeclarations")
            .varargs()
            .addStatement("return $T.styleAttr(cssDeclarations)", ClassName.get("luvml", "C"))
            .build());

        // Compile-time catch: a fragment as the first argument binds to these (more specific than CharSequence...),
        // and the result type is not a fragment, so the enclosing call fails to compile.
        // data("x") alone is a data-* attribute missing its value: give it a type that fits nowhere, so it is a compile
        // error. Two strings are the attribute; anything else is the <data> element (E.data).
        classBuilder.addMethod(MethodSpec.methodBuilder("data")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .addAnnotation(AnnotationSpec.builder(Deprecated.class).addMember("forRemoval", "true").build())
            .addJavadoc("A data-* attribute needs a value: data(name, value). The data element needs value(..): data(value(\"8\"), \"Eight\").\n")
            .returns(ClassName.get("luvml", "DataAttributeWithoutValue"))
            .addParameter(String.class, "nameWithoutValue")
            .addStatement("throw new IllegalArgumentException(\"data(\\\"\" + nameWithoutValue + \"\\\") needs a value: data(name, value)\")")
            .build());
        addFragmentPassedAsTextCatch(classBuilder, "class_", "class_");
        addFragmentPassedAsTextCatch(classBuilder, "classAttr", "classAttr");
        addFragmentPassedAsTextCatch(classBuilder, "styleAttr", "styleAttr");

        // data method for data-* attributes
        classBuilder.addMethod(MethodSpec.methodBuilder("data")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(HtmlAttribute.class)
            .addParameter(String.class, "name")
            .addParameter(String.class, "value")
            .addStatement("return stringAttribute(\"data-\" + name, value)")
            .build());

        // event method for event handlers
        classBuilder.addMethod(MethodSpec.methodBuilder("event")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(HtmlAttribute.class)
            .addParameter(String.class, "eventName")
            .addParameter(String.class, "handler")
            .addStatement("return stringAttribute(\"on\" + eventName, handler)")
            .build());


        // xmlns attribute
        classBuilder.addMethod(MethodSpec.methodBuilder("xmlns")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(HtmlAttribute.class)
            .addParameter(String.class, "value")
            .addStatement("return stringAttribute(\"xmlns\", value)")
            .build());
    }
    
    /**
     * Convert attribute name to valid Java method name.
     * Examples: "accept-charset" -> "acceptCharset", "http-equiv" -> "httpEquiv"
     */
    private String toMethodName(String attrName) {
        if (attrName.equals("class")) return "classAttr"; // Reserved keyword
        if (attrName.equals("for")) return "forAttr"; // Reserved keyword

        // An attribute named like an element gets the Attr suffix (span -> spanAttr, title -> titleAttr, ...).
        // With both E.* and A.* imported, span("x") used to bind to the attribute silently (<p span="x">).
        // The element keeps the plain name because elements are written far more often.
        if (HtmlElementData.ALL_ELEMENTS.containsKey(attrName)) return toValidJavaMethodName(attrName) + "Attr";

        return toValidJavaMethodName(attrName);
    }
    
    /**
     * Convert any string to a valid Java method name.
     * Handles dashes, dots, spaces, and special characters.
     * Examples: 
     * - "aria-expanded" -> "ariaExpanded"
     * - "aria-expanded_true" -> "ariaExpandedTrue" 
     * - "accept-charset" -> "acceptCharset"
     * - "_blank" -> "blank"
     */
    private String toValidJavaMethodName(String input) {
        if (input == null || input.isEmpty()) {
            return "attr";
        }
        
        // Remove leading underscores and convert to camelCase
        var cleaned = input.replaceAll("^_+", ""); // Remove leading underscores
        // Split on various separators and special characters
        var parts = cleaned.split("[-._\\s/+:;,=]+");
        var result = new StringBuilder();
        
        for (int i = 0; i < parts.length; i++) {
            var part = parts[i];
            if (!part.isEmpty()) {
                if (i == 0) {
                    // First part: lowercase
                    result.append(part.toLowerCase());
                } else {
                    // Subsequent parts: capitalize first letter
                    result.append(Character.toUpperCase(part.charAt(0)));
                    if (part.length() > 1) {
                        result.append(part.substring(1).toLowerCase());
                    }
                }
            }
        }
        
        var methodName = result.toString();
        
        // Ensure it doesn't start with a number
        if (!methodName.isEmpty() && Character.isDigit(methodName.charAt(0))) {
            methodName = "attr" + Character.toUpperCase(methodName.charAt(0)) + methodName.substring(1);
        }
        
        // Handle empty result
        if (methodName.isEmpty()) {
            methodName = "attr";
        }
        
        // Handle Java reserved keywords
        if (isJavaReservedKeyword(methodName)) {
            methodName = methodName + "Attr";
        }
        
        return methodName;
    }
    
    /**
     * Generate scoped method name to avoid conflicts for attributes that exist in multiple contexts.
     * Examples: type -> typeForm, typeLink, typeDeprecated
     */
    private String getScopedMethodName(String baseName, AttributeScope scope) {
        // For common conflicting attributes, add scope suffix
        var conflictingAttributes = Set.of("type", "size");
        
        if (conflictingAttributes.contains(baseName)) {
            return switch (scope) {
                case FORM_ELEMENTS -> baseName + "Form";
                case LINK_ELEMENTS -> baseName + "Link";
                case MEDIA_ELEMENTS -> baseName + "Media";
                case TABLE_ELEMENTS -> baseName + "Table";
                case SPECIFIC_ELEMENTS -> baseName + "Specific";
                case METADATA_ELEMENTS -> baseName + "Meta";
                case INTERACTIVE_ELEMENTS -> baseName + "Interactive";
                case UNIVERSAL -> baseName + "Global";
                default -> baseName + "Attr";
            };
        }
        
        // For non-conflicting attributes, return base name
        return baseName;
    }
    
    /**
     * Check if a string is a Java reserved keyword.
     */
    private boolean isJavaReservedKeyword(String word) {
        var keywords = Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", 
            "class", "const", "continue", "default", "do", "double", "else", "enum", 
            "extends", "final", "finally", "float", "for", "goto", "if", "implements", 
            "import", "instanceof", "int", "interface", "long", "native", "new", "null", 
            "package", "private", "protected", "public", "return", "short", "static", 
            "strictfp", "super", "switch", "synchronized", "this", "throw", "throws", 
            "transient", "try", "void", "volatile", "while", "true", "false", "var"
        );
        return keywords.contains(word.toLowerCase());
    }
}