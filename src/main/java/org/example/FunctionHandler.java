package org.example;

import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.Option;

import java.util.*;


public class FunctionHandler {

    public static final List<String> advancedFunctions = Arrays.asList(
            "@number()",
            "@string()",
            "@integer()",
            "@boolean()",
            "@array()",
            "@object()",
            "@null()",
            "@scalar()"
    );

    public static boolean hasTypeFunction(String expr) {
        for (String fn : advancedFunctions) {
            if (expr.contains(fn)) {
                return true;
            }
        }
        return false;
    }

    public static boolean matchesFunction(Object node, String function) {
        if(function.equals("@number()")) {
            return node instanceof TraversalProperties.NumberWrapper;
        }
        if(function.equals("@string()")) {
            return node instanceof TraversalProperties.StringWrapper;
        }
        if(function.equals("@boolean()")) {
            return node instanceof TraversalProperties.BooleanWrapper;
        }
        if(function.equals("@integer()")) {
            if (node instanceof TraversalProperties.NumberWrapper) {
                if (!(String.valueOf(node).contains("."))) {
                    return true;
                }
            }
        }
        if(function.equals("@array()")) {
            return node instanceof List<?>;
        }
        if(function.equals("@object()")) {
            return (node instanceof Map<?,?>) || (node instanceof List<?>);
        }
        if(function.equals("@null()")) {
            return (node == null);
        }
        if(function.equals("@scalar()")) {
            return (node instanceof  TraversalProperties.NumberWrapper) || (node instanceof TraversalProperties.StringWrapper) || (node instanceof TraversalProperties.BooleanWrapper) || (node == null);
        }
        return false;
    }

    public static List<String> processFunctions(String jsonPathExpression,Object root) {
        List<String> finalResults = new ArrayList<>();
        String advancedFunction = null;
        int functionStart = -1;
        for(String function : advancedFunctions) {
            if(jsonPathExpression.contains(function)) {
                functionStart = jsonPathExpression.indexOf(function);
                advancedFunction = function;
                break;
            }
        }

        if(advancedFunction == null)
        {
            return finalResults;
        }
        String basePathSubString = jsonPathExpression.substring(0,functionStart);
        Configuration config = Configuration.builder().options().build();
        Object node = JsonPath.using(config).parse(root).read(basePathSubString);
        if(matchesFunction(node,advancedFunction)){
            finalResults.add(basePathSubString);
        }
        return finalResults;
    }
}