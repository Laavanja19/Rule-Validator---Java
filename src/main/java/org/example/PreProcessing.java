package org.example;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.Option;
import com.jayway.jsonpath.Predicate;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PreProcessing {
    static List<String> expanded;
    static List<String> expandedArray = new ArrayList<>();
    static List<PredicateBoundary> boundaries = new ArrayList<>();
    static Configuration config = Configuration.builder().options(Option.AS_PATH_LIST).build();
    static boolean isExpanded = false;

    public static List<PredicateBoundary> getAdvancedPredicateBoundaries(String expr) {
        Stack<Integer> stack = new Stack<>();
        int start = -1;

        for (int i = 0; i < expr.length(); i++) {
            char c = expr.charAt(i);

            if (c == '[') {
                if (stack.isEmpty()) {
                    start = i;
                }
                stack.push(i);
            } else if (c == ']') {
                if (stack.isEmpty()) {
                    throw new RuntimeException("Extra closing bracket at position " + i);
                }
                stack.pop();

                if (stack.isEmpty() && start != -1) {
                    String filter = expr.substring(start + 1, i);
                    if (Document.hasAdvancedFeatures(filter)) {
                        boundaries.add(new PredicateBoundary(start, i, filter));
                    }
                    start = -1;
                }
            } else if(c == '^') {
                start = i;
                boundaries.add(new PredicateBoundary(start,i,"^"));
            }
        }
        if (!stack.isEmpty()) {
            throw new RuntimeException("Unbalanced brackets in expression: " + expr);
        }

        return boundaries;
    }


    public static List<String> getPathsBeforeFiltering(String jsonPathExpression, Object root) {
        List<String> paths = List.of();
        List<String> filteredPaths = new ArrayList<>(List.of());
        Configuration config = Configuration.builder().options(Option.AS_PATH_LIST).build();
        paths = JsonPath.using(config).parse(root).read(jsonPathExpression);
        for (String path : paths) {
            Object node = JsonPath.parse(root).read(path);
            if (node instanceof TraversalProperties.StringWrapper || node instanceof TraversalProperties.NumberWrapper || node instanceof TraversalProperties.BooleanWrapper) {
                continue;
            } else {
                filteredPaths.add(path);
            }

        }
        Gson gson = new GsonBuilder().setPrettyPrinting().serializeNulls().create();
        System.out.println("Paths before ? : " + filteredPaths);
        return filteredPaths;
    }

    public static List<String> expandPaths(Object root, List<String> paths) {
        expanded = new ArrayList<>();
        expandedArray = new ArrayList<>();
        for (Object pathObj : paths) {
            String path = (String) pathObj;

            Object node = JsonPath.parse(root).read(path);
            if (node instanceof Map<?, ?> mapNode) {
                for (Map.Entry<?, ?> entry : mapNode.entrySet()) {
                    Object key = entry.getKey();
                    Object value = entry.getValue();
                    String childPath = path + "['" + key + "']";
                    expanded.add(childPath);
                    expandedArray.add(childPath);
                    System.out.println("Expanded Path : " + childPath);
                }
            } else {
                expanded.add(path);
            }
        }
        return expanded;
    }

    public static List<String> handlePrimitives(Object node, String subStringPath) {
        List<String> primitiveResults = new ArrayList<>();
        System.out.println("Node is a Primitive: " + node);
        boolean truthy = true;
        int index = 0;
        int endIndex = 0;
        String reducedExpr = "";
        String expression = MetaPredicate.PredicateFeatures.processAdvancedFeatures(subStringPath, node);
        if (expression.contains("?")) {
            index = expression.indexOf("(");
            endIndex = expression.lastIndexOf(")");
            reducedExpr = expression.substring(index , endIndex+1);
        } else {
            index = expression.indexOf("(");
            endIndex = expression.lastIndexOf(")");
            reducedExpr = expression.substring(index + 1, endIndex);
        }
        reducedExpr = MetaPredicate.PredicateFeatures.substituteValues(reducedExpr, Document.getRootDocument());
        System.out.println("EvaluateExpression : " + reducedExpr);
        Object evaluatedResult = MetaPredicate.PredicateFeatures.evaluatedResulting(reducedExpr, node);
        evaluatedResult = MetaPredicate.PredicateFeatures.isTruthy(evaluatedResult);
        System.out.println("Processed Value: " + evaluatedResult);
        if (evaluatedResult instanceof Boolean) {
            truthy = (Boolean) evaluatedResult;
        }
        if (truthy) {
            String path = TraversalProperties.getPath(node);
            primitiveResults.add(path);
        }
        return primitiveResults;
    }

    public static List<String> handleArrays(Object node, String subStringPath) {
        List<String> arrayResults = new ArrayList<>();
        System.out.println("Node is an Array Expanded from an Object: " + node);
        int index = 0;
        int endIndex = 0;
        boolean truthy = true;
        String reducedExpr = "";
        String expression = MetaPredicate.PredicateFeatures.processAdvancedFeatures(subStringPath, node);
        if (expression.contains("?")) {
            index = expression.indexOf("(");
            endIndex = expression.lastIndexOf(")");
            reducedExpr = expression.substring(index + 1, endIndex);
        } else {
            index = expression.indexOf("[");
            endIndex = expression.lastIndexOf("]");
            reducedExpr = expression.substring(index + 1, endIndex);
        }
        reducedExpr = MetaPredicate.PredicateFeatures.substituteValues(reducedExpr, Document.getRootDocument());
        System.out.println("EvaluateExpression : " + reducedExpr);
        Object evaluatedResult = MetaPredicate.PredicateFeatures.evaluatedResulting(reducedExpr, node);
        evaluatedResult = MetaPredicate.PredicateFeatures.isTruthy(evaluatedResult);
        System.out.println("Processed Value: " + evaluatedResult);
        if (evaluatedResult instanceof Boolean) {
            truthy = (Boolean) evaluatedResult;
        } else if (evaluatedResult == null) {
            truthy = false;
        }
        if (truthy) {
            String path = TraversalProperties.getPath(node);
            arrayResults.add(path);
        }
        return arrayResults;
    }

    public static List<String> applyIntermediatePath(List<String> intermediateResults,String remainingString,List<String> filteredResults) {
        if (!remainingString.isEmpty()) {
            try {
                System.out.println("Intermediate path to apply: " + remainingString);
                String normalizedPath = remainingString.startsWith("$") ? remainingString : "$" + remainingString;

                Object midResult = JsonPath.using(config)
                        .parse(intermediateResults)
                        .read(normalizedPath);


                filteredResults.add((String) midResult);

            } catch (Exception e) {
                System.out.println("Error applying intermediate path: " + e.getMessage());
            }
        } else {
            filteredResults.addAll(intermediateResults);
        }
        return filteredResults;
    }

    public static List<String> evaluateFinalResults(String jsonPathExpression, Object root) throws Exception {
        Object currentRoot = root;
        String replaceExpression = "";
        String result = jsonPathExpression;
        List<String> filteredResults = new ArrayList<>(List.of());
        String remainingString = "";


        if (!Document.hasAdvancedFeatures(jsonPathExpression)) {
            filteredResults = JsonPath.using(config).parse(root).read(jsonPathExpression);

        } else {
            boundaries = getAdvancedPredicateBoundaries(jsonPathExpression);
            Queue<String> pathQueue = new LinkedList<>();
            for (int i = 0; i < boundaries.size(); i++) {
                String getPathSubString = result.substring(0, boundaries.get(i).start);
                List<String> getPath = new ArrayList<>();
                if(i==0) {
                    getPath = getPathsBeforeFiltering(getPathSubString, root);
                } else {
                    for(String path : filteredResults) {
                        Object node = JsonPath.parse(root).read(path);
                        if(node instanceof  TraversalProperties.StringWrapper || node instanceof TraversalProperties.NumberWrapper || node instanceof TraversalProperties.BooleanWrapper) {
                            continue;
                        } else {
                            getPath.add(path);
                        }
                    }
                }
                filteredResults = new ArrayList<>(List.of());
                List<String> finalPaths = expandPaths(root, getPath);
                for (String path : finalPaths) {
                    pathQueue.add(path);
                }

                while (!pathQueue.isEmpty()) {
                    String currentPath = pathQueue.poll();
                    Object node = JsonPath.parse(root).read(currentPath);
                    Object parentNode = TraversalProperties.getParent(node);
                    jsonPathExpression = result.replace(getPathSubString, currentPath);
                    if (i + 1 < boundaries.size()) {
                        int findIndexPredicate = jsonPathExpression.indexOf(boundaries.get(i+1).expression);
                        replaceExpression = jsonPathExpression.substring(0, findIndexPredicate-1);
                        remainingString = result.substring(boundaries.get(i).end + 1, boundaries.get(i + 1).start).trim();
                    } else {
                        replaceExpression = jsonPathExpression.substring(0, jsonPathExpression.length());
                        remainingString = result.substring(boundaries.get(i).end + 1, result.length());
                    }

                    try {
                        if (node instanceof TraversalProperties.StringWrapper || node instanceof TraversalProperties.NumberWrapper || node instanceof TraversalProperties.BooleanWrapper) {
                            List<String> primitiveResults = handlePrimitives(node, boundaries.get(i).expression);
                            applyIntermediatePath(primitiveResults,remainingString,filteredResults);

                        } else if (node instanceof List && parentNode instanceof Map && expandedArray.contains(currentPath)) {
                            List<String> arrayResults = handleArrays(node, boundaries.get(i).expression);
                            applyIntermediatePath(arrayResults,remainingString,filteredResults);

                        } else {
                            //replaceExpression = replaceExpression.replace(pathBeforeExpansion, currentPath);
                            Predicate predicate = new MetaPredicate.PredicateFeatures(replaceExpression, currentRoot);
                            replaceExpression = replaceExpression.replace(boundaries.get(i).expression, "?");

                            filteredResults.addAll(JsonPath.using(config).parse(currentRoot).read(replaceExpression, predicate));
                        }
                    } catch (Exception e) {
                        System.out.println("Processing failed for path: " + currentPath + " -> " + e.getMessage());
                    }
                }
            }
        }
        return filteredResults;
    }
}