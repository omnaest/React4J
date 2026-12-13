package org.omnaest.react4j.testsupport;

import java.io.IOException;
import java.util.Optional;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;

/**
 * Serialises a node the way the real {@code /ui} mapper does for the purposes of a field-presence assertion. This module has no Jackson jdk8 module on
 * its test classpath (Spring Boot brings it in the application), and a node's base class holds an {@link Optional}, so a plain mapper cannot write
 * any node; this one writes an {@code Optional} as its content or {@code null}. The end-to-end proof through the real mapper is in react4j-core
 * ({@code RendererFieldParityGuardTest}, {@code UnchangedOutputPinTest}).
 */
public final class NodeJson
{
    private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(optionalModule());

    private NodeJson()
    {
    }

    public static JsonNode of(Object node)
    {
        return MAPPER.valueToTree(node);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static SimpleModule optionalModule()
    {
        SimpleModule module = new SimpleModule();
        module.addSerializer(Optional.class, new StdSerializer<Optional>(Optional.class) {
            private static final long serialVersionUID = 1L;

            @Override
            public void serialize(Optional value, JsonGenerator generator, SerializerProvider provider) throws IOException
            {
                if (value.isPresent())
                {
                    provider.defaultSerializeValue(value.get(), generator);
                }
                else
                {
                    generator.writeNull();
                }
            }
        });
        return module;
    }
}
