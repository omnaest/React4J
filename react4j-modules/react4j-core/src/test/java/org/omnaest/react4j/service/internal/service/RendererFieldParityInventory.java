package org.omnaest.react4j.service.internal.service;

import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.omnaest.react4j.domain.raw.Node;
import org.omnaest.react4j.service.internal.nodes.AbstractNode;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ser.BeanPropertyWriter;
import com.fasterxml.jackson.databind.ser.PropertyWriter;
import com.fasterxml.jackson.databind.ser.std.BeanSerializerBase;

/**
 * The field inventory of {@link RendererFieldParityGuardTest}: every node class that has a registered static HTML renderer, every node class reachable from
 * their serialised properties, and for each of them the property set that the given mapper ACTUALLY serialises.
 * <p>
 * The property set is read from the mapper's own {@link BeanSerializerBase} (the writers it will invoke), not from a count of {@code @JsonProperty}
 * annotations: that is what makes a public getter without the annotation, a renamed property and an {@code @JsonIgnore} count the way they count on the wire.
 * Each property is keyed by the serialised class plus the property name ({@code NavigationBarNode.Entry#linkedId}), never by the node {@code type} string,
 * because the grid and the table both name their sub-nodes {@code ROW} and {@code CELL}.
 * <p>
 * Reachability: a property whose declared type (looking through collections, maps and optionals) is a concrete class that is a {@link Node} or a member
 * class of an inventoried class is followed. Abstract and interface typed properties (the child content properties such as {@code List<Node>}) are not
 * followed, their children are inventoried through their own registrations. The properties every node inherits from {@link AbstractNode} are not followed
 * either (they lead to the context data model, which is not a rendered node).
 */
final class RendererFieldParityInventory
{
    private static final String                NODE_PACKAGE_PREFIX = "org.omnaest.react4j";

    private final Map<String, Property>        propertiesByKey     = new TreeMap<>();
    private final Map<Class<?>, Set<Property>> propertiesByClass   = new LinkedHashMap<>();

    private RendererFieldParityInventory()
    {
    }

    /**
     * One serialised property of one class.
     */
    static final class Property
    {
        private final Class<?> owner;
        private final String   name;
        private final boolean  declaredByAbstractNode;
        private final String   type;

        Property(Class<?> owner, String name, boolean declaredByAbstractNode, String type)
        {
            this.owner = owner;
            this.name = name;
            this.declaredByAbstractNode = declaredByAbstractNode;
            this.type = type;
        }

        /**
         * @return the declared type of the property as Jackson sees it, for the messages
         */
        String type()
        {
            return this.type;
        }

        Class<?> owner()
        {
            return this.owner;
        }

        String name()
        {
            return this.name;
        }

        /**
         * @return true for {@code target}, {@code uiContextIds} and {@code uiContextData}, which every node inherits
         */
        boolean declaredByAbstractNode()
        {
            return this.declaredByAbstractNode;
        }

        String key()
        {
            return keyOf(this.owner, this.name);
        }
    }

    static String classKey(Class<?> type)
    {
        String packageName = type.getPackageName();
        return type.getName()
                   .substring(packageName.isEmpty() ? 0 : packageName.length() + 1)
                   .replace('$', '.');
    }

    static String keyOf(Class<?> owner, String propertyName)
    {
        return classKey(owner) + "#" + propertyName;
    }

    static RendererFieldParityInventory of(ObjectMapper mapper, Collection<Class<?>> registeredNodeClasses)
    {
        RendererFieldParityInventory inventory = new RendererFieldParityInventory();
        Deque<Class<?>> queue = new ArrayDeque<>(registeredNodeClasses);
        Set<Class<?>> visited = new LinkedHashSet<>();
        while (!queue.isEmpty())
        {
            Class<?> nodeClass = queue.removeFirst();
            if (visited.add(nodeClass))
            {
                inventory.inventory(mapper, nodeClass, visited, queue);
            }
        }
        return inventory;
    }

    private void inventory(ObjectMapper mapper, Class<?> nodeClass, Set<Class<?>> visited, Deque<Class<?>> queue)
    {
        JsonSerializer<Object> serializer;
        try
        {
            serializer = mapper.getSerializerProviderInstance()
                               .findValueSerializer(nodeClass);
        }
        catch (Exception e)
        {
            throw new IllegalStateException("no serializer for node class " + nodeClass.getName(), e);
        }
        if (!(serializer instanceof BeanSerializerBase))
        {
            throw new IllegalStateException("node class " + nodeClass.getName() + " is not serialised by a bean serializer but by " + serializer.getClass()
                                                                                                                                                .getName()
                                            + ": the field inventory cannot see its properties");
        }
        Set<Property> properties = new LinkedHashSet<>();
        Iterator<PropertyWriter> writers = serializer.properties();
        while (writers.hasNext())
        {
            PropertyWriter writer = writers.next();
            boolean declaredByAbstractNode = writer instanceof BeanPropertyWriter && ((BeanPropertyWriter) writer).getMember()
                                                                                                                  .getDeclaringClass() == AbstractNode.class;
            Property property = new Property(nodeClass, writer.getName(), declaredByAbstractNode, String.valueOf(writer.getType()));
            properties.add(property);
            Property previous = this.propertiesByKey.put(property.key(), property);
            if (previous != null && previous.owner() != nodeClass)
            {
                throw new IllegalStateException("two classes share the inventory key " + property.key() + ": " + previous.owner()
                                                                                                                         .getName()
                                                + " and " + nodeClass.getName());
            }
            if (!declaredByAbstractNode)
            {
                this.follow(writer.getType(), nodeClass, visited, queue);
            }
        }
        this.propertiesByClass.put(nodeClass, properties);
    }

    private void follow(JavaType type, Class<?> parent, Set<Class<?>> visited, Deque<Class<?>> queue)
    {
        if (type == null)
        {
            return;
        }
        if (type.isContainerType() || type.isReferenceType())
        {
            this.follow(type.getContentType(), parent, visited, queue);
            this.follow(type.getKeyType(), parent, visited, queue);
            return;
        }
        Class<?> raw = type.getRawClass();
        boolean concrete = !raw.isInterface() && !Modifier.isAbstract(raw.getModifiers()) && !raw.isEnum() && !raw.isPrimitive() && !raw.isArray();
        boolean ours = raw.getName()
                          .startsWith(NODE_PACKAGE_PREFIX);
        boolean isNode = Node.class.isAssignableFrom(raw);
        boolean isMemberOfAnInventoriedClass = raw.getEnclosingClass() != null && (visited.contains(raw.getEnclosingClass()) || raw.getEnclosingClass() == parent);
        if (concrete && ours && (isNode || isMemberOfAnInventoriedClass) && !visited.contains(raw))
        {
            queue.addLast(raw);
        }
    }

    /**
     * @return every inventoried property by its key, in key order
     */
    Map<String, Property> propertiesByKey()
    {
        return this.propertiesByKey;
    }

    /**
     * @return every inventoried node class, in discovery order
     */
    Set<Class<?>> classes()
    {
        return this.propertiesByClass.keySet();
    }
}
