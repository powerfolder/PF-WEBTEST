import static com.kms.katalon.core.testcase.TestCaseFactory.findTestCase
import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject
import org.openqa.selenium.By as By
import org.openqa.selenium.JavascriptExecutor as JavascriptExecutor
import org.openqa.selenium.Keys as Keys
import org.openqa.selenium.WebDriver as WebDriver
import org.openqa.selenium.WebElement as WebElement
import com.kms.katalon.core.model.FailureHandling as FailureHandling
import com.kms.katalon.core.webui.driver.DriverFactory as DriverFactory
import com.kms.katalon.core.webui.keyword.WebUiBuiltInKeywords as WebUI
import internal.GlobalVariable as GlobalVariable
import com.kms.katalon.core.mobile.keyword.MobileBuiltInKeywords as Mobile
import com.kms.katalon.core.cucumber.keyword.CucumberBuiltinKeywords as CucumberKW
import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.windows.keyword.WindowsBuiltinKeywords as Windows
import static com.kms.katalon.core.testobject.ObjectRepository.findWindowsObject
import static com.kms.katalon.core.testdata.TestDataFactory.findTestData
import static com.kms.katalon.core.checkpoint.CheckpointFactory.findCheckpoint
import com.kms.katalon.core.testcase.TestCase as TestCase
import com.kms.katalon.core.testdata.TestData as TestData
import com.kms.katalon.core.testobject.TestObject as TestObject
import com.kms.katalon.core.checkpoint.Checkpoint as Checkpoint

GlobalVariable.userName = generateRandomString(8)

GlobalVariable.userLastName = generateRandomString(8)

GlobalVariable.userEmail = generateRandomEmail().toLowerCase()

GlobalVariable.PhoneNumber = generateRandomPhoneNumber()

WebUI.callTestCase(findTestCase('Login/Pretest - Admin Login'), [('variable') : ''], FailureHandling.OPTIONAL)

WebUI.click(findTestObject('LeftNavigationIcons/account'))

WebUI.click(findTestObject('Accounts/CreateButton'))

WebUI.click(findTestObject('Accounts/ClickCreateAccount'))

WebUI.click(findTestObject('Accounts/SaveButton'))

WebUI.delay(2)

String actualText = WebUI.getText(findTestObject('Accounts/Edit_Accounts - PowerFolder/Save_check')).trim()

actualText = actualText.replaceAll('[^\\p{L}\\p{N}\\s]', '').trim()

println('Texte nettoyé : ' + actualText)

if (actualText.equals('Account Updated') || actualText.equals('Bitte alle fehlenden Felder ausfüllen') || actualText.equals('Please fill in all missing fields')) {
    System.out.println('✅ Le texte est valide : ' + actualText)
} else {
    System.out.println('❌ Le texte ne correspond pas aux attentes : ' + actualText)

    WebUI.takeScreenshot()

    // Modification de l'expression régulière pour inclure la nouvelle variation du message attendu
    WebUI.verifyMatch(actualText, 'Account Updated|Bitte alle fehlenden Felder ausfüllen|Please fill in all missing fields', true, FailureHandling.STOP_ON_FAILURE)
}

boolean dialogStillOpen = (Boolean) ((JavascriptExecutor) DriverFactory.getWebDriver()).executeScript(
	"var el = document.getElementById('pica_account_dialog'); return !!(el && el.classList.contains('show'));")

if (dialogStillOpen) {
	WebUI.click(findTestObject('Accounts/Edit_Accounts - PowerFolder/button_Cancel'))
}

new org.openqa.selenium.support.ui.WebDriverWait(DriverFactory.getWebDriver(), java.time.Duration.ofSeconds(10)).until { d ->
	!((Boolean) ((JavascriptExecutor) d).executeScript(
		"var el = document.getElementById('pica_account_dialog'); return !!(el && el.classList.contains('show'));"))
}

WebUI.click(findTestObject('Accounts/CreateButton'))

WebUI.click(findTestObject('Accounts/ClickCreateAccount'))

WebUI.setText(findTestObject('Accounts/InputUserOrEmail'), GlobalVariable.userEmail)

WebUI.click(findTestObject('Accounts/SaveButton'))

WebUI.refresh()

WebUI.delay(5)

WebElement btn = findAccount(GlobalVariable.userEmail)

WebUI.executeJavaScript('arguments[0].click()', Arrays.asList(btn))

WebUI.closeBrowser()

String generateRandomString(int length) {
    String characters = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz'

    StringBuilder randomString = new StringBuilder()

    Random random = new Random()

    for (int i = 0; i < length; i++) {
        randomString.append(characters.charAt(random.nextInt(characters.length())))
    }
    
    return randomString.toString().toLowerCase()
}

String generateRandomEmail() {
    return generateRandomString(8) + '@qa-automated-webtest.com'
}

String generateRandomPhoneNumber() {
    Random random = new Random()

    return String.format('(%03d) %03d-%04d', random.nextInt(1000), random.nextInt(1000), random.nextInt(10000))
}

WebElement findAccount(String searchKey) {
    WebDriver driver = DriverFactory.getWebDriver()

    String key = searchKey.contains('@') ? searchKey.substring(0, searchKey.indexOf('@')) : searchKey

    new org.openqa.selenium.support.ui.WebDriverWait(driver, java.time.Duration.ofSeconds(10)).until(
        org.openqa.selenium.support.ui.ExpectedConditions.presenceOfElementLocated(
            By.xpath("//table[@id='accounts_table']/tbody/tr[@id]")))

    String xp = "//table[@id='accounts_table']/tbody/tr[contains(@data-search-keys,'" + key + "') or .//*[self::a or self::button][contains(@title,'" + key + "') or contains(text(),'" + key + "')]]/td[1]/span"
    return driver.findElement(By.xpath(xp))
}

