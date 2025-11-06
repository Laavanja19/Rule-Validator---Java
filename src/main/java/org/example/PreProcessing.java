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

    public static List<PredicateBoundary> getAdvancedPredicateBoundaries(String expr) {
        Stack<Integer> stack = new Stack<>();

        for (String fn : FunctionHandler.advancedFunctions) {
            int index = expr.indexOf(fn);
            while (index != -1) {
                boundaries.add(new PredicateBoundary(index, index + fn.length() - 1, fn));
                index = expr.indexOf(fn, index + fn.length());
            }
        }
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
                boundaries.add(new PredicateBoundary(start,i+1,"^"));
            }else if(c == '~') {
                start = i;
                boundaries.add(new PredicateBoundary(start,i+1,"~"));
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
        if (jsonPathExpression.matches(".*\\.\\.$")) {
            jsonPathExpression = jsonPathExpression.replaceAll("\\.\\.$", "..*");
        }
        paths = JsonPath.using(config).parse(root).read(jsonPathExpression);

        for (String path : paths) {
            Object node = JsonPath.parse(root).read(path);
//            if (node instanceof TraversalProperties.StringWrapper || node instanceof TraversalProperties.NumberWrapper || node instanceof TraversalProperties.BooleanWrapper) {
//                continue;
//            } else {
                filteredPaths.add(path);
            //}

        }
        Gson gson = new GsonBuilder().setPrettyPrinting().serializeNulls().create();
        System.out.println("Paths before ? : " + filteredPaths);
        return filteredPaths;
    }

    public static List<String> expandPaths(String jsonPathExpression,Object root, List<String> paths) {
        expanded = new ArrayList<>();
        expandedArray = new ArrayList<>();
        List<String> removeDuplicatesInArray = new ArrayList<>();
        for (Object pathObj : paths) {
            String path = (String) pathObj;

            Object node = JsonPath.parse(root).read(path);
            if(jsonPathExpression.endsWith("..*") || jsonPathExpression.endsWith("..")) {
                if(!removeDuplicatesInArray.contains(path)) {
                    expanded.add(path);
                    removeDuplicatesInArray.add(path);
                    System.out.println("Expanded Path: " + path);
                }

                if (node instanceof Map<?, ?> mapNode) {
                    for (Map.Entry<?, ?> entry : mapNode.entrySet()) {
                        Object key = entry.getKey();
                        Object value = entry.getValue();
                        String childPath = path + "['" + key + "']";
                        if(!removeDuplicatesInArray.contains(childPath)) {
                            expanded.add(childPath);
                            removeDuplicatesInArray.add(childPath);
                        }
                        expandedArray.add(childPath);
                        System.out.println("Expanded Path : " + childPath);
                    }
                } else {
                    if(!removeDuplicatesInArray.contains(path)) {
                        expanded.add(path);
                        removeDuplicatesInArray.add(path);
                        System.out.println("Expanded Path :" + path);
                    }
                }
            } else {
                if (node instanceof Map<?, ?> mapNode) {
                    for (Map.Entry<?, ?> entry : mapNode.entrySet()) {
                        Object key = entry.getKey();
                        Object value = entry.getValue();
                        String childPath = path + "['" + key + "']";
                        if(!removeDuplicatesInArray.contains(childPath)) {
                            expanded.add(childPath);
                            removeDuplicatesInArray.add(childPath);
                        }
                        expandedArray.add(childPath);
                        System.out.println("Expanded Path : " + childPath);
                    }
                } else {
                    if(!removeDuplicatesInArray.contains(path)) {
                        expanded.add(path);
                        removeDuplicatesInArray.add(path);
                        System.out.println("Expanded Path :" + path);
                    }
                }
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

    public static List<String> applyIntermediatePath(Object root, List<String> intermediateResults, String remainingString, List<String> filteredResults) {
        if (!remainingString.isEmpty()) {
            try {
                System.out.println("Intermediate path to apply: " + remainingString);
                String normalizedPath = remainingString.startsWith("$") ? remainingString : "$" + remainingString;

                for (String path : intermediateResults) {
                    Object midNode = JsonPath.parse(root).read(path);
                    List<String> midPaths = JsonPath.using(config).parse(midNode).read(normalizedPath);

                    for (String subPath : midPaths) {
                        String combined = combinePathsOfIntermediateResults(path, subPath);
                        filteredResults.add(combined);
                    }
                }

            } catch (Exception e) {
                System.out.println("Error applying intermediate path: " + e.getMessage());
            }
        } else {
            filteredResults.addAll(intermediateResults);
        }
        return filteredResults;
    }

    public static String combinePathsOfIntermediateResults(String base, String relative) {
        String cleaned = relative.replaceFirst("^\\$\\.?","");
        if (base.endsWith("]")) {
            return base  + cleaned;
        } else {
            return base + "['" + cleaned + "']";
        }
    }

    public static void handleMatchFunction(String expr, Object currentNode, List<String> filteredResults) {
        Pattern pattern = Pattern.compile("((?:@[a-zA-Z0-9_\\.]*|[a-zA-Z0-9_\\.]+))\\.match\\(/(.*?)/([a-z]*)\\)");
        Matcher matcher = pattern.matcher(expr);

        if (matcher.find()) {
            String valueExpr = matcher.group(1);
            String regex = matcher.group(2);
            String flags = matcher.group(3);

            Object evaluatedValue = MetaPredicate.PredicateFeatures.processAdvancedFeatures(valueExpr, currentNode);
            if(evaluatedValue.toString().startsWith("$")) {
                evaluatedValue = currentNode;
            }
            String strValue = evaluatedValue != null ? evaluatedValue.toString() : "";

            if (strValue.startsWith("\"") && strValue.endsWith("\"") && strValue.length() >= 2) {
                strValue = strValue.substring(1, strValue.length() - 1);
            }

            System.out.println("EvaluatedValue: " + strValue);
            int flagBits = 0;
            if (flags != null) {
                if (flags.contains("i")) flagBits |= Pattern.CASE_INSENSITIVE;
            }
            boolean matches = false;
            if (!strValue.isEmpty()) {
                matches = Pattern.compile(regex, flagBits).matcher(strValue).find();
            }
            if (matches) {
                filteredResults.add(TraversalProperties.getPath(currentNode));
            }
        }
    }

    public static List<String> evaluateFinalResults(String jsonPathExpression, Object root) throws Exception {
        Object currentRoot = root;
        String replaceExpression = "";
        String result = jsonPathExpression;
        List<String> filteredResults = new ArrayList<>(List.of());
        String remainingString = "";

        if (!Document.hasAdvancedFeatures(jsonPathExpression) && !FunctionHandler.hasTypeFunction(jsonPathExpression)) {
            filteredResults = JsonPath.using(config).parse(root).read(jsonPathExpression);

        }
        else {
            boundaries = getAdvancedPredicateBoundaries(jsonPathExpression);
            Queue<String> pathQueue = new LinkedList<>();
            for (int i = 0; i < boundaries.size(); i++) {
                String getPathSubString = result.substring(0, boundaries.get(i).start);
                List<String> getPath = new ArrayList<>();
                if(i==0) {
                    getPath = getPathsBeforeFiltering(getPathSubString, root);
                    filteredResults=getPath;
                } else {
                    for(String path : filteredResults) {
//                        Object node = JsonPath.parse(root).read(path);
//                        if(node instanceof  TraversalProperties.StringWrapper || node instanceof TraversalProperties.NumberWrapper || node instanceof TraversalProperties.BooleanWrapper) {
//                            if(FunctionHandler.hasTypeFunction(boundaries.get(i).expression)) {
//                                getPath.add(path);
//                            } else {
//                                continue;
//                            }
//                        } else {
                            getPath.add(path);
                       // }
                    }
                }

                List<String> parentResults = new ArrayList<>(List.of());
                if(boundaries.get(i).expression == "^") {
                    if(i+1<boundaries.size()) {
                        remainingString = result.substring(boundaries.get(i).end, boundaries.get(i + 1).start);
                    } else {
                        remainingString = result.substring(boundaries.get(i).end,result.length());
                    }
                    for(String path : filteredResults) {
                        Object parentNode = TraversalProperties.getParent(JsonPath.using(Configuration.builder().build()).parse(root).read(path));
                        parentResults.add(TraversalProperties.getPath(parentNode));
                    }
                    filteredResults = new ArrayList<>();
                    applyIntermediatePath(root,parentResults, remainingString, filteredResults);
                } else if(boundaries.get(i).expression == "~") {
                    List<String> propertyResults = new ArrayList<>();
                    if(i+1<boundaries.size()) {
                        remainingString = result.substring(boundaries.get(i).end, boundaries.get(i + 1).start);
                    } else {
                        remainingString = result.substring(boundaries.get(i).end,result.length());
                    }
                    for(String path : filteredResults) {
                        Object currentNode = JsonPath.parse(root).read(path);
                        propertyResults.add(TraversalProperties.getPath(currentNode));

                    }
                    filteredResults = new ArrayList<>();
                    applyIntermediatePath(root,propertyResults, remainingString, filteredResults);
                }

                else{
                    filteredResults = new ArrayList<>(List.of());

                    List<String> finalPaths = expandPaths(getPathSubString,root, getPath);
                    for (String path : finalPaths) {
                        pathQueue.add(path);
                    }

                    while (!pathQueue.isEmpty()) {
                        String currentPath = pathQueue.poll();
                        Object node = JsonPath.parse(root).read(currentPath);
                        Object parentNode = TraversalProperties.getParent(node);
                        jsonPathExpression = result.replace(getPathSubString, currentPath);
                        if (i + 1 < boundaries.size()) {
                            System.out.println(boundaries.get(i + 1).expression);

                            int findIndexPredicate = jsonPathExpression.indexOf(boundaries.get(i + 1).expression);
                            remainingString = result.substring(boundaries.get(i).end + 1, boundaries.get(i + 1).start).trim();

                            System.out.println(findIndexPredicate);
                            if (FunctionHandler.hasTypeFunction(boundaries.get(i + 1).expression) || boundaries.get(i + 1).expression == "^" || boundaries.get(i+1).expression == "~") {
                                int remainingStringIndex = jsonPathExpression.indexOf(remainingString);
                                if(!remainingString.equals("")) {
                                    replaceExpression = jsonPathExpression.substring(0, remainingStringIndex);
                                } else {
                                    replaceExpression = jsonPathExpression.substring(0,findIndexPredicate);
                                }

                            } else {
                                int remainingStringIndex = jsonPathExpression.indexOf(remainingString);
                                if(!remainingString.equals("")) {
                                    replaceExpression = jsonPathExpression.substring(0, remainingStringIndex);
                                } else {
                                    replaceExpression = jsonPathExpression.substring(0,findIndexPredicate-1);
                                }
                            }

                        } else {
                            System.out.println("JSONPath Expression : " + jsonPathExpression);
                            System.out.println("Boundaries: " + boundaries.get(i).end + 1 + "Result Length: " + result.length());
                            remainingString = result.substring(boundaries.get(i).end + 1, result.length()).trim();
                            System.out.println("Remaining String:" + remainingString);
                            int remainingStringIndex = jsonPathExpression.indexOf(remainingString);
                            if(!remainingString.equals("")) {
                                replaceExpression = jsonPathExpression.substring(0, remainingStringIndex);
                            } else {
                                replaceExpression = jsonPathExpression.substring(0,jsonPathExpression.length());
                            }

                        }

                        try {
                            if (FunctionHandler.hasTypeFunction(replaceExpression)) {
                                List<String> functionResults = FunctionHandler.processFunctions(replaceExpression, root);
                                applyIntermediatePath(root,functionResults,remainingString,filteredResults);

                            }else if(replaceExpression.contains(".match")) {
                                handleMatchFunction(replaceExpression, node, filteredResults);

                            }else if (node instanceof TraversalProperties.StringWrapper || node instanceof TraversalProperties.NumberWrapper || node instanceof TraversalProperties.BooleanWrapper) {
                                List<String> primitiveResults = handlePrimitives(node, boundaries.get(i).expression);
                                applyIntermediatePath(root, primitiveResults, remainingString, filteredResults);
                            } else if (node instanceof List && parentNode instanceof Map && expandedArray.contains(currentPath)) {
                                List<String> arrayResults = handleArrays(node, boundaries.get(i).expression);
                                applyIntermediatePath(root,arrayResults, remainingString, filteredResults);

                            } else {
                                //replaceExpression = replaceExpression.replace(pathBeforeExpansion, currentPath);
                                Predicate predicate = new MetaPredicate.PredicateFeatures(replaceExpression, currentRoot);
                                replaceExpression = replaceExpression.replace(boundaries.get(i).expression, "?");
                                System.out.println("Replace Expression :" + replaceExpression);
                                int predicateIndex = replaceExpression.indexOf("?");
                                replaceExpression = replaceExpression.substring(0,predicateIndex+2);

                                List<String> predicateResults = JsonPath.using(config).parse(currentRoot).read(replaceExpression, predicate);
                                applyIntermediatePath(root,predicateResults,remainingString,filteredResults);
                            }
                        } catch (Exception e) {
                            System.out.println("Processing failed for path: " + currentPath + " -> " + e.getMessage());
                        }
                    }
                }
            }
        }
        return filteredResults;
    }
}