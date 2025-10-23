package org.example;

import java.util.*;

import org.example.Document;
public class TraversalProperties {
    private static final IdentityHashMap<Object, Object> traversalMap = new IdentityHashMap<>();
    private static final IdentityHashMap<Object,String> pathMap = new IdentityHashMap<>();
    private static TraversalProperties instance;
    private static Object rootDocument;

    private TraversalProperties(Object rootDocument) {
        this.rootDocument = rootDocument;
        generateParentChildMap(rootDocument, null);
        generatePathMap(rootDocument,"$");
    }

    public static TraversalProperties getTraversalMap(Object rootDocument) {
        if (instance == null) {
            instance = new TraversalProperties(rootDocument);
        }
        return instance;
    }

    public static void generateParentChildMap(Object current, Object parent) {
        if (parent != null) {
            traversalMap.put(current, parent);
        }
        if (current instanceof Map) {
            for (Map.Entry<?, ?> entry: ((Map<?, ?>) current).entrySet()) {
                Object value = wrapObjects(entry.getValue());
                //((Map<Object,Object>) current).put(entry.getKey(),value);
                generateParentChildMap(value,current);
            }
        } else if (current instanceof List) {
            List<?> list = (List<?>) current;
            for (int i = 0; i < list.size(); i++) {
                Object item = wrapObjects(list.get(i));
                ((List<Object>) list).set(i,item);
                generateParentChildMap(item, current);
            }
        }
    }

    public static void generatePathMap(Object node,String path) {
        pathMap.put(node,path);
        if (node instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) node;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                generatePathMap(entry.getValue(), path + "['" + entry.getKey() + "']");
            }
        } else if (node instanceof List) {
            List<?> list = (List<?>) node;
            for (int i = 0; i < list.size(); i++) {
                generatePathMap(list.get(i), path + "[" + i + "]");
            }
        }
    }

    public static String getPath(Object currentNode) {
        return pathMap.get(currentNode);
    }

    public static Object wrapPrint(Object node) {
        if (node instanceof String) {
            return new StringWrapper((String) node);
        } else if (node instanceof Number) {
            return new TraversalProperties.NumberWrapper((Number) node);
        } else if (node instanceof Map) {
            Map<Object, Object> map = (Map<Object, Object>) node;
            for (Map.Entry<Object, Object> entry : map.entrySet()) {
                entry.setValue(wrapPrint(entry.getValue()));
            }
            return map;
        } else if (node instanceof List) {
            List<Object> list = (List<Object>) node;
            for (int i = 0; i < list.size(); i++) {
                list.set(i, wrapPrint(list.get(i)));
            }
            return list;
        } else {
            return node;
        }
//        if (value instanceof String) {
//            return new StringWrapper((String) value);
//        }
//        else if(value instanceof Number) {
//            return new NumberWrapper((Number) value);
//        }
//        else if(value instanceof Boolean) {
//            return new BooleanWrapper((Boolean) value);
//        }
//        return value;
    }

    public static Object getParent(Object currentNode) {
        if (currentNode == null) return null;
        Object wrapped = wrapPrint(currentNode);
        return traversalMap.get(wrapped);
    }

    public static class StringWrapper {
        public String value;
        public StringWrapper(String value) {
            this.value = value;
        }
        @Override
        public String toString(){
            return value;
        }
    }

    public static class NumberWrapper {
        public Number value;
        public NumberWrapper(Number value) {
            this.value = value;
        }
        @Override
        public String toString() {
            return String.valueOf(value);
        }
    }

    public static class BooleanWrapper {
        public Boolean value;
        public BooleanWrapper(Boolean value) {
            this.value = value;
        }
        @Override
        public String toString() {
            return String.valueOf(value);
        }
    }

    public static Object wrapObjects(Object value) {
        if(value instanceof String) {
            return new StringWrapper((String) value);
        }
        else if(value instanceof Number) {
            return new NumberWrapper((Number) value);
        }
        else if(value instanceof Boolean) {
            return new BooleanWrapper((Boolean) value);
        }
        return value;
    }
}
