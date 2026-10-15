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
        if (clazz.isAnnotationPresent(IntentPriority.class)) {
            return clazz.getAnnotation(IntentPriority.class).value();
        }
        // Fallback static mapping
        String className = clazz.getName();
        if (className.contains("LoginTest")) return 1;
        if (className.contains("USPatentAllScenariosTest")) return 2;
        if (className.contains("USTrademarkAllScenariosTest")) return 3;
        if (className.contains("USTMImageDownloadTest")) return 4;
        if (className.contains("AUPatentAllScenariosTest")) return 5;
        if (className.contains("AUTrademarkAllScenariosTest")) return 6;
        if (className.contains("EPPatentAllScenariosTest")) return 7;
        if (className.contains("GlobalPatentAllScenariosTest")) return 8;
        if (className.contains("Cfr37Test")) return 9;
        if (className.contains("AttorneyWithdrawalTest")) return 10;
        if (className.contains("ChangeOfCorrespondenceAddressTest")) return 11;
        if (className.contains("ChangeOfAddressPatentTest")) return 12;
        if (className.contains("CorrectOrUpdateApplicantName146Test") || className.contains("UpdateApplicantName146Test")) return 13;
        if (className.contains("LogoutTest")) return 99;

        return 100;
    }
}
