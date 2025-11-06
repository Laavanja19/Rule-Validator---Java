package org.example;

import com.google.gson.Gson;
import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.Option;
import com.jayway.jsonpath.Predicate;


import java.util.*;
import org.apache.commons.jexl3.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;



public class MetaPredicate {
    public static class PredicateFeatures implements Predicate {
        private final String jsonPathExpression;
        private Object rootDocument;

        public PredicateFeatures(String jsonPathExpression, Object doc) {
            this.jsonPathExpression = jsonPathExpression;
            this.rootDocument = doc;

            TraversalProperties.getTraversalMap(rootDocument);
        }

        @Override
        public boolean apply(PredicateContext context) {
            Object currentNode = context.item();
            String expression = processAdvancedFeatures(jsonPathExpression, currentNode);
            System.out.println(expression);
            int startIndex, endIndex = 0;
            String reducedExpr = "";
            String evaluatedExpression = "";
            List<?> targetNodes = List.of();
            int newValue = 0;
            Boolean boolResult = false;
            if (expression.contains("?")) {
                startIndex = expression.indexOf("?");
                endIndex = expression.lastIndexOf("]");
                reducedExpr = expression.substring(startIndex + 1, endIndex);
            } else {
                startIndex = expression.indexOf("(");
                endIndex = expression.indexOf("]",startIndex);
                reducedExpr = expression.substring(startIndex , endIndex);
            }
            System.out.println("Reduced Expression: " + reducedExpr);
            reducedExpr = substituteValues(reducedExpr,rootDocument);
            System.out.println("Substituted Expression: " + reducedExpr);
            Object value = evaluatedResulting(reducedExpr,currentNode);
            Object parent = Document.getMetaData(currentNode, NodeMetaData.PARENT);
            if (!expression.contains("?"))
            {
                if (parent instanceof List) {
                    targetNodes = new ArrayList<>((List<?>) parent);
                }
                newValue = (Integer) value;
                boolResult = (currentNode.equals(targetNodes.get(newValue)));
            } else {
                value = isTruthy(value);
                if(value instanceof Boolean) {
                    boolResult = (Boolean) value;
                }
            }
            System.out.println("*****************************");
            return boolResult;
        }


        public static String processAdvancedFeatures(String jsonPathExpression, Object currentNode) {
            String result = jsonPathExpression;
            if (jsonPathExpression.contains("@.length")) {
                result = replaceLength(result, currentNode);
            }
            if (jsonPathExpression.contains("@property")) {
                result = replaceProperty(result, currentNode);
            }
            if (jsonPathExpression.contains("@parentProperty")) {
                result = replaceParentProperty(result, currentNode);
            }
            if (jsonPathExpression.contains("@parent")) {
                result = replaceParent(result, currentNode);
            }
            if (jsonPathExpression.contains("@path")) {
                result = replacePath(result, currentNode);
            }
            if (jsonPathExpression.contains("@root")) {
                result = replaceRoot(result, currentNode);
            }
            if(jsonPathExpression.contains("@")) {
                result = replaceAt(result,currentNode);
            }
            return result;
        }


        public static String replaceLength(String jsonPathExpression, Object currentNode) {
            String result = jsonPathExpression;
            Object getLengthObject = Document.getMetaData(currentNode, NodeMetaData.LENGTH);
            System.out.println("Length: " + getLengthObject);
            if (getLengthObject instanceof Integer) {
                result = result.replace("@.length", String.valueOf(getLengthObject));
            }
            return result;
        }

        public static String replaceProperty(String jsonPathExpression, Object currentNode) {
            String result = jsonPathExpression;
            Object getPropertyObject = Document.getMetaData(currentNode, NodeMetaData.PROPERTY);
            System.out.println(getPropertyObject);
            try {
                Integer.parseInt(String.valueOf(getPropertyObject));
            } catch (Exception e) {
                getPropertyObject = "\"" + String.valueOf(getPropertyObject) + "\"";
            }
            result = result.replace("@property", String.valueOf(getPropertyObject));
            return result;
        }

        public static String replaceParentProperty(String jsonPathExpression, Object currentNode) {
            String result = jsonPathExpression;
            Object getParentObject = Document.getMetaData(currentNode, NodeMetaData.PARENT_PROPERTY);
            try {
                Integer.parseInt(String.valueOf(getParentObject));
            } catch (Exception e) {
                getParentObject = "\"" + String.valueOf(getParentObject) + "\"";
            }
            result = result.replace("@parentProperty", String.valueOf(getParentObject));
            return result;
        }

       public static String replaceParent(String jsonPathExpression, Object currentNode) {
            String result = jsonPathExpression;
            int parentStartIndex = 0;
            String parentValue;
            Object parentNode = Document.getMetaData(currentNode,NodeMetaData.PARENT);
            Object grandParentNode = TraversalProperties.getParent(parentNode);
            if(grandParentNode != null) {
                parentValue = result.replace("@parent", "$.");

            } else {
                parentValue = result.replace("@parent","$");
            }

            return parentValue;
       }

        public static String replacePath(String jsonPathExpression, Object currentNode) {
            String result = jsonPathExpression;
            Object getPath = Document.getMetaData(currentNode, NodeMetaData.PATH);
            result = result.replace("@path", "\"" + String.valueOf(getPath) + "\"");
            return result;
        }

        public static String replaceRoot(String jsonPathExpression, Object currentNode) {
            String result = jsonPathExpression;
            result = result.replace("@root", "$");
            //String filteredPath = processPaths(result,currentNode);
            return result;
        }

       public static String replaceAt(String jsonPathExpression, Object currentNode) {
            String result = jsonPathExpression;
            result = result.replace("@",String.valueOf(Document.getMetaData(currentNode,NodeMetaData.PATH)));
            return result;
       }


        public static boolean isTruthy(Object value) {
            if (value == null)
                return false;

            if (value instanceof Boolean)
                return (Boolean) value;

            if (value instanceof Integer) {
                return (Integer) value != 0;
            }

            if(value instanceof Double) {
                return (Double) value != 0;
            }

            if (value instanceof String) {
                return !((String) value).isEmpty();
            }

            if (value instanceof List) {
                return !((List<Object>) value).isEmpty();
            }

            if (value instanceof Map) {
                return !((Map<Object, Object>) value).isEmpty();
            }

            if (value instanceof TraversalProperties.StringWrapper) {
                return !((TraversalProperties.StringWrapper) value).value.isEmpty();
            }
            if (value instanceof TraversalProperties.NumberWrapper) {
                return ((TraversalProperties.NumberWrapper) value).value.doubleValue() != 0;
            }
            if (value instanceof TraversalProperties.BooleanWrapper) {
                return ((TraversalProperties.BooleanWrapper) value).value;
            }

            return true;
        }


        public static String substituteValues(String expression, Object root) {
            String pathsOnBothSides =
                    ".*(?:\\\"|')?\\$+(?:\\.?[A-Za-z0-9_\\[\\]\\.']+)+(?:\\\"|')?\\s*(?:===|!==|==|!=|>=|<=|>|<)\\s*(?:\\\"|')?\\$+(?:\\.?[A-Za-z0-9_\\[\\]\\.']+)+(?:\\\"|')?.*";

            if (expression.matches(pathsOnBothSides)) {
                System.out.println("Skipped substitution since both sides are JSONPaths : " + expression);
                Pattern pattern = Pattern.compile("(\\$+(?:\\.?[A-Za-z0-9_\\$\\[\\]'\".]+)+)\\s*(===|!==|==|!=|>=|<=|>|<)\\s*(\\$+(?:\\.?[A-Za-z0-9_\\$\\[\\]'\".]+)+)");
                Matcher matcher = pattern.matcher(expression);

                if (matcher.find()) {
                    String leftPath = matcher.group(1).trim();
                    String operator = matcher.group(2).trim();
                    String rightPath = matcher.group(3).trim();

                    Object leftVal = JsonPath.parse(root).read(leftPath);
                    Object rightVal = JsonPath.parse(root).read(rightPath);

                    String newLeftPath = "\"" + TraversalProperties.getPath(leftVal) + "\"";
                    String newRightPath = "\"" + TraversalProperties.getPath(rightVal) + "\"";

                    System.out.println("Left Path: " + newLeftPath);
                    System.out.println("Right Path: " + newRightPath);
                    expression = expression.replace(leftPath, newLeftPath);
                    expression = expression.replace(rightPath, newRightPath);
                    System.out.println(expression);
                }
                return expression;
            }


            //Pattern pattern = Pattern.compile("\\$+(?:\\.?[a-zA-Z0-9_\\$\\[\\]'\".]+)+");

            Pattern pattern = Pattern.compile("\\$(?:\\.[a-zA-Z0-9_\\$]+|\\[[^\\]]+\\])+");

            //Pattern pattern = Pattern.compile("(?<![\\.\\]])\\$+(?:\\.?[a-zA-Z0-9_\\[\\]'{}/\".]+)+");
            //Pattern pattern = Pattern.compile("(?<![\\w\\.\\]])\\$+(?:\\.?[a-zA-Z0-9_\\[\\]'{}/\".]+)+");

            Matcher matcher = pattern.matcher(expression);

            StringBuffer sb = new StringBuffer();
            while (matcher.find()) {
                String jsonPath = matcher.group().trim();
                Configuration config = Configuration.builder().options().build();
                Object nodeValue;
                try {
                    nodeValue = JsonPath.using(config).parse(root).read(jsonPath);
                } catch (Exception e) {
                    nodeValue = null;
                }

                Object finalValue = nodeValue;
                if (finalValue instanceof List) {
                    List<?> list = (List<?>) finalValue;
                    if (list.size() == 1) {
                        Object single = list.get(0);
                        if (single instanceof Map && ((Map<?, ?>) single).size() == 1 && ((Map<?, ?>) single).containsKey("value")) {
                            finalValue = ((Map<?, ?>) single).get("value");
                        } else {
                            finalValue = single;
                        }
                    }
                }
                int endIdx = matcher.end();
                String afterPath = expression.substring(endIdx);

                boolean hasComparisonAfter = afterPath.matches("\\s*(===|!==|==|!=|>=|<=|>|<).*");
                String replacement;
                if (!hasComparisonAfter) {
                    replacement = String.valueOf(isTruthy(finalValue));
                } else {
                    try {
                        Integer.parseInt(String.valueOf(finalValue));
                        replacement = String.valueOf(finalValue);
                    } catch (Exception e1) {
                        try {
                            Double.parseDouble(String.valueOf(finalValue));
                            replacement = String.valueOf(finalValue);
                        } catch (Exception e2) {
                            replacement = "\"" + String.valueOf(finalValue) + "\"";
                        }
                    }
                }

                matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
            }
            matcher.appendTail(sb);
            expression = sb.toString();
            if(Document.hasStringMethods(expression)) {
                expression = handleStringFunctions(expression);
            }
            return expression;
        }

        public static String handleStringFunctions(String expression) {
            Pattern fnPattern = Pattern.compile("\"([^\"]+)\"\\.(\\w+)\\(([^)]*)\\)");
            String previousExpression;

            do {
                previousExpression = expression;
                Matcher matcher = fnPattern.matcher(expression);
                StringBuffer sb = new StringBuffer();

                while (matcher.find()) {
                    String base = matcher.group(1);
                    String fnName = matcher.group(2);
                    String argument = matcher.group(3).trim();
                    System.out.println("ArgsRaw: " + argument);

                    String result;
                    try {
                        String arg = argument.replaceAll("^'|'$", "");
                        System.out.println("Argument: " + arg);
                        switch (fnName) {
                            case "charAt":
                                result = String.valueOf(base.charAt(Integer.parseInt(arg)));
                                break;
                            case "codePointAt":
                                result = String.valueOf(base.codePointAt(Integer.parseInt(arg)));
                                break;
                            case "concat":
                                result = String.valueOf(base.indexOf(arg));
                                break;
                            case "endsWith":
                                result = String.valueOf(base.endsWith(arg));
                                break;
                            case "includes":
                                result = String.valueOf(base.contains(arg));
                                break;
                            case "indexOf":
                                result = String.valueOf(base.indexOf(arg));
                                break;
                            case "lastIndexOf":
                                result = String.valueOf(base.lastIndexOf(arg));
                                break;


                            case "startsWith":
                                result = String.valueOf(base.startsWith(arg));
                                break;

                            case "toLowerCase":
                                result = "\"" + base.toLowerCase() + "\"";
                                break;
                            case "toUpperCase":
                                result = "\"" + base.toUpperCase() + "\"";
                                break;
                            default:
                                result = "\"" + base + "\"";
                                break;
                        }
                    } catch (Exception e) {
                        result = "\"" + base + "\"";
                    }

                    matcher.appendReplacement(sb, result);
                }


                matcher.appendTail(sb);
                expression = sb.toString();
            } while(!previousExpression.equals(expression));
            return expression;
        }




        //Using Jexl Evaluator
        public static Object evaluatedResulting(String reducedExpression,Object currentNode) {
            JexlEngine jexl  = new JexlBuilder().create();
            JexlContext context = new MapContext();
            String expressionString = reducedExpression;
            JexlExpression expression = jexl.createExpression(expressionString);
            Object resulting = expression.evaluate(context);
            System.out.println("Resulting : " + resulting);
            return resulting;
        }
    }
}





