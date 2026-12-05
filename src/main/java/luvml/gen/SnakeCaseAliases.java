package luvml.gen;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import java.util.HashSet;
import java.util.function.Predicate;
import javax.lang.model.element.Modifier;
import luvml.AttributeCategory;
import luvml.BooleanAttribute;
import luvml.EnumAttribute;
import luvml.HtmlAttribute;
import luvml.HtmlAttributeData;

/**
 * For every hyphenated attribute (aria-label, accept-charset, http-equiv), the snake_case spelling as well: aria_label(..)
 * is ariaLabel(..). luvs writes hyphenated CSS names that way (font_size), and coding agents guess it for attributes too.
 */
final class SnakeCaseAliases {
    private SnakeCaseAliases() {}

    static void addTo(TypeSpec.Builder classBuilder, Predicate<String> hasNoArgForm) {
        var done = new HashSet<String>();
        for (var a : HtmlAttributeData.ALL_ATTRIBUTES_LIST) {
            var name = a.attribute();
            if (!name.contains("-") || name.contains("*") || name.startsWith("on") || a.categories().contains(AttributeCategory.DEPRECATED) || !done.add(name)) continue;
            var snake = name.replace('-', '_');
            var camel = camel(name);
            switch (a.type()) {
                case BOOLEAN -> {
                    classBuilder.addMethod(alias(snake, camel, BooleanAttribute.class, null));
                    classBuilder.addMethod(alias(snake, camel, BooleanAttribute.class, TypeName.BOOLEAN));
                }
                case ENUM -> {
                    classBuilder.addMethod(alias(snake, camel, EnumAttribute.class, TypeName.get(String.class)));
                    if (a.enumValues().contains("true") && a.enumValues().contains("false")) classBuilder.addMethod(alias(snake, camel, EnumAttribute.class, TypeName.BOOLEAN));
                    if (hasNoArgForm.test(camel)) classBuilder.addMethod(alias(snake, camel, EnumAttribute.class, null));
                }
                default -> classBuilder.addMethod(alias(snake, camel, HtmlAttribute.class, TypeName.get(String.class)));
            }
        }
    }

    private static MethodSpec alias(String snake, String camel, Class<?> returns, TypeName parameter) {
        var m = MethodSpec.methodBuilder(snake)
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .addJavadoc("Same as {@link #$L}, spelled as luvs spells hyphenated names.\n", camel + (parameter == null ? "()" : "(" + parameter + ")"))
            .returns(returns);
        if (parameter == null) return m.addStatement("return $L()", camel).build();
        return m.addParameter(parameter, "value").addStatement("return $L(value)", camel).build();
    }

    static String camel(String name) {
        var parts = name.split("-");
        var b = new StringBuilder(parts[0]);
        for (var i = 1; i < parts.length; i++) b.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
        return b.toString();
    }
}
