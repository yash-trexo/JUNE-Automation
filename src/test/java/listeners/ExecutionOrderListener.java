package listeners;

import annotations.IntentPriority;
import org.testng.IMethodInstance;
import org.testng.IMethodInterceptor;
import org.testng.ITestContext;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Custom TestNG method interceptor to run tests based on intent priority.
 * It groups and sorts classes by their @IntentPriority class annotation,
 * and sorts test cases within each class by their method-level priority.
 */
public class ExecutionOrderListener implements IMethodInterceptor {

    @Override
    public List<IMethodInstance> intercept(List<IMethodInstance> methods, ITestContext context) {
        List<IMethodInstance> sortedMethods = new ArrayList<>(methods);

        Collections.sort(sortedMethods, new Comparator<IMethodInstance>() {
            @Override
            public int compare(IMethodInstance m1, IMethodInstance m2) {
                Class<?> class1 = m1.getMethod().getRealClass();
                Class<?> class2 = m2.getMethod().getRealClass();

                int intentPriority1 = getIntentPriority(class1);
                int intentPriority2 = getIntentPriority(class2);

                if (intentPriority1 != intentPriority2) {
                    return Integer.compare(intentPriority1, intentPriority2);
                }

                // If they belong to the same intent, sort by method priority
                int methodPriority1 = m1.getMethod().getPriority();
                int methodPriority2 = m2.getMethod().getPriority();
                return Integer.compare(methodPriority1, methodPriority2);
            }
        });

        return sortedMethods;
    }

    private int getIntentPriority(Class<?> clazz) {
        Class<?> current = clazz;
        while (current != null && current != Object.class) {
            if (current.isAnnotationPresent(IntentPriority.class)) {
                return current.getAnnotation(IntentPriority.class).value();
            }
            current = current.getSuperclass();
        }
        return 100; // Default priority if no @IntentPriority is declared
    }
}
