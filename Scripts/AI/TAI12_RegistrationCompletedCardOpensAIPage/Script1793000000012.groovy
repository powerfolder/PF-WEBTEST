import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject
import static com.kms.katalon.core.testcase.TestCaseFactory.findTestCase
import com.kms.katalon.core.model.FailureHandling as FailureHandling
import com.kms.katalon.core.util.KeywordUtil
import com.kms.katalon.core.webui.keyword.WebUiBuiltInKeywords as WebUI
import internal.GlobalVariable as GlobalVariable
import org.openqa.selenium.By
import org.openqa.selenium.WebElement
import org.apache.commons.lang3.RandomStringUtils
import ai.AiPage as AiPage
import ai.McpClient as McpClient
import credentials.CredentialsManager as CredentialsManager
import helpers.LocalizedText as LocalizedText
import helpers.WindowTitle as WindowTitle
import login.LoginHelper as LoginHelper
import utils.AccountApi as AccountApi

// AI12 / PFS-6196: the AI card on the page after the registration
AiPage.requireConnectorOn()

WebUI.openBrowser('')
WebUI.maximizeWindow()
WebUI.navigateToUrl(GlobalVariable.URL)
WindowTitle.verify('Login')

// The login page offers "Sign up" only with self-registration on (server.register.enabled), e.g. not on mimas
if (!WebUI.waitForElementPresent(findTestObject('Registration/Page_Login - PowerFolder/ClickOnRegisterNewAccount'), 5)) {
    KeywordUtil.markWarning('Self-registration is off on this server (no "Sign up" on the login page) - '
        + 'the AI card after the registration cannot be checked here')
    WebUI.closeBrowser()
    return
}

WebUI.click(findTestObject('Registration/Page_Login - PowerFolder/ClickOnRegisterNewAccount'))
String email = 'tai12_' + RandomStringUtils.randomAlphanumeric(8).toLowerCase() + '@qa-automated-webtest.com'
WebUI.setText(findTestObject('Registration/Page_Register - PowerFolder/input_Cration_Register_Email'), email)
WebUI.setText(findTestObject('Registration/Page_Register - PowerFolder/input_Cration_Register_Password'), GlobalVariable.Pass)
WebUI.check(findTestObject('Registration/Page_Register - PowerFolder/AcceptTermsAndConditions'))
WebUI.click(findTestObject('Registration/Page_Register - PowerFolder/RegisterButton'))
WebUI.delay(3)
WindowTitle.verify('Register')

WebUI.waitForElementVisible(findTestObject('AI/Page_Register/card_ai_button'), 10)
LocalizedText.verifyText(findTestObject('AI/Page_Register/card_ai_title'), 'ai_hint_files')
LocalizedText.verifyText(findTestObject('AI/Page_Register/card_ai_button'), 'action_connect_ai')

WebUI.click(findTestObject('AI/Page_Register/card_ai_button'))
WebUI.waitForElementVisible(findTestObject('AI/Page_AI/input_connector_url'), 15)
// A new account waits for its activation and is not signed in: the plain page; signed in: the page in the app
if (WebUI.waitForElementPresent(findTestObject('AI/Menu/nav_menu'), 2)) {
    AiPage.verifyInApp()
} else {
    AiPage.verifyPublic()
}

WebUI.closeBrowser()
