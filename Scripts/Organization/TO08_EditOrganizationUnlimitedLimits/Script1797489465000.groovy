import static com.kms.katalon.core.testcase.TestCaseFactory.findTestCase
import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject

import com.kms.katalon.core.model.FailureHandling as FailureHandling
import com.kms.katalon.core.testobject.SelectorMethod as SelectorMethod
import com.kms.katalon.core.webui.driver.DriverFactory as DriverFactory
import com.kms.katalon.core.webui.keyword.WebUiBuiltInKeywords as WebUI
import internal.GlobalVariable as GlobalVariable
import org.apache.commons.lang3.RandomStringUtils as RandomStringUtils
import org.openqa.selenium.By as By
import org.openqa.selenium.WebElement as WebElement
import organization.OrganizationName as OrganizationName

/*
 * PFS-6179: the unlimited button next to maximum accounts and storage in the organization dialog, as server admin.
 * Unlimited is stored as 999999999 accounts and 9999 GB. The field then shows an infinity overlay instead of the
 * input and hides its unlimited button; the clear button switches it back to a number.
 */

/* An organization with 10 accounts and 2 GB, its dialog open */
WebUI.callTestCase(findTestCase('Organization/Pre_test/Create_Org'), [:], FailureHandling.STOP_ON_FAILURE)

String organizationName = GlobalVariable.organisationName

waitForDialog()

verifyNumbers('10', '2')

/* Step 1: unlimited accounts and storage, still unlimited after saving */
WebUI.click(findTestObject('Organization/UnlimitedAccountsButton'))

WebUI.click(findTestObject('Organization/UnlimitedStorageButton'))

WebUI.delay(1)

verifyUnlimited()

assert isShown('Organization/SaveButton') : 'Save: hidden for unlimited accounts and storage'

saveAndReopen(organizationName)

verifyUnlimited()

/* Step 2: the dialog is shared - after the unlimited organization, a new one starts with empty fields */
closeDialog()

WebUI.click(findTestObject('Organization/DropDownToggle'))

WebUI.click(findTestObject('Organization/CreateOrganization'))

waitForDialog()

WebUI.setText(findTestObject('Organization/InputName'), OrganizationName.withSuffix('Organisation_' + RandomStringUtils.randomNumeric(4)))

WebUI.delay(1)

verifyNumbers('', '')

assert !isShown('Organization/SaveButton') : 'Save: offered without maximum accounts and storage'

/* Save comes with the numbers, so it was missing only for them */
WebUI.setText(findTestObject('Organization/InputMaxNumber'), '1')

WebUI.setText(findTestObject('Organization/Page_Organizations - PowerFolder/organization_storage'), '1')

WebUI.delay(1)

assert isShown('Organization/SaveButton') : 'Save: hidden with name, maximum accounts and storage'

closeDialog()

/* Step 3: back from unlimited to numbers, kept after saving */
openOrganization(organizationName)

verifyUnlimited()

WebUI.click(findTestObject('Organization/ClearMaxAccountsButton'))

WebUI.click(findTestObject('Organization/ClearStorageButton'))

WebUI.delay(1)

verifyNumbers('', '')

assert !isShown('Organization/SaveButton') : 'Save: offered without maximum accounts and storage'

WebUI.setText(findTestObject('Organization/InputMaxNumber'), '5')

WebUI.setText(findTestObject('Organization/Page_Organizations - PowerFolder/organization_storage'), '3')

WebUI.delay(1)

assert isShown('Organization/SaveButton') : 'Save: hidden for 5 accounts and 3 GB'

saveAndReopen(organizationName)

verifyNumbers('5', '3')

closeDialog()

WebUI.closeBrowser()

void waitForDialog() {
    WebUI.waitForElementVisible(findTestObject('Organization/InputName'), 10)

    /* Save is offered only once members, groups and notes are loaded */
    WebUI.delay(2)
}

void closeDialog() {
    WebUI.click(findTestObject('Organization/Page_Organizations - PowerFolder/button_Cancel_organization'))

    assert WebUI.waitForElementNotVisible(findTestObject('Organization/InputName'), 10) : 'Organization dialog: still open after cancel'

    WebUI.delay(1)
}

void openOrganization(String name) {
    WebElement link = DriverFactory.getWebDriver().findElement(By.xpath("//*[self::a or self::button][contains(text(),'" + name + "')]"))

    WebUI.executeJavaScript('arguments[0].click()', Arrays.asList(link))

    waitForDialog()
}

/* Save, then open the organization as the server has it now */
void saveAndReopen(String name) {
    WebUI.click(findTestObject('Organization/SaveButton'))

    assert WebUI.waitForElementNotVisible(findTestObject('Organization/InputName'), 10) : name + ': dialog still open after saving'

    WebUI.refresh()

    WebUI.delay(3)

    openOrganization(name)
}

void verifyUnlimited() {
    verifyField('Organization/InputMaxNumber', 'Organization/UnlimitedAccountsOverlay', 'Organization/UnlimitedAccountsButton', '999999999', true)

    verifyField('Organization/Page_Organizations - PowerFolder/organization_storage', 'Organization/UnlimitedStorageOverlay', 'Organization/UnlimitedStorageButton', '9999', true)
}

void verifyNumbers(String accounts, String storage) {
    verifyField('Organization/InputMaxNumber', 'Organization/UnlimitedAccountsOverlay', 'Organization/UnlimitedAccountsButton', accounts, false)

    verifyField('Organization/Page_Organizations - PowerFolder/organization_storage', 'Organization/UnlimitedStorageOverlay', 'Organization/UnlimitedStorageButton', storage, false)
}

/* Unlimited: the overlay instead of the input, no unlimited button. A number: the input and the unlimited button. */
void verifyField(String input, String overlay, String unlimitedButton, String value, boolean unlimited) {
    assert isShown(overlay) == unlimited : overlay + ': should be ' + visibility(unlimited)

    assert isShown(input) != unlimited : input + ': should be ' + visibility(!unlimited)

    assert isShown(unlimitedButton) != unlimited : unlimitedButton + ': should be ' + visibility(!unlimited)

    String actual = WebUI.getAttribute(findTestObject(input), 'value')

    assert actual == value : input + ': value ' + actual + ' instead of ' + value
}

/* Without waiting: the overlay exists only once a field was unlimited in this page */
boolean isShown(String objectId) {
    String xpath = findTestObject(objectId).getSelectorCollection().get(SelectorMethod.XPATH)

    return DriverFactory.getWebDriver().findElements(By.xpath(xpath)).any { it.isDisplayed() }
}

String visibility(boolean shown) {
    return shown ? 'visible' : 'hidden'
}
