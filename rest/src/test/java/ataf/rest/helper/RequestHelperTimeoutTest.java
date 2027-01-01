package ataf.rest.helper;

import ataf.core.assertions.CustomAssertions;
import ataf.core.assertions.strategy.impl.TestNGAssertionStrategy;
import io.restassured.specification.RequestSpecification;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

public class RequestHelperTimeoutTest {

    @BeforeClass
    public void setUpAssertions() {
        CustomAssertions.setStrategy(new TestNGAssertionStrategy());
    }

    @AfterMethod
    public void reset() {
        new RequestHelper().resetParameters();
    }

    @Test
    public void setTimeouts_negativeSocketTimeout_keepsPreviousTimeout() {
        RequestHelper helper = new RequestHelper();
        int previousTimeout = helper.getTimeout();
        RequestSpecification previousSpecification = helper.getRequestSpecification();

        CustomAssertions.assertThrows(IllegalArgumentException.class, () -> helper.setTimeouts(10_000, -1));

        CustomAssertions.assertEquals(helper.getTimeout(), previousTimeout);
        CustomAssertions.assertTrue(helper.getRequestSpecification() == previousSpecification,
                "A failed timeout change must keep the previous request specification.");
    }
}
