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

// AI01 / PFS-6196: the menu entry "AI" opens /mcp inside the app, for a user and for a server admin
AiPage.requireConnectorOn()

// User
WebUI.callTestCase(findTestCase('My Account/Pre_test/Create Account'), [:], FailureHandling.STOP_ON_FAILURE)
verifyMenuEntryOpensAIPage()
logout()

// Server admin
LoginHelper.enterCredentials(CredentialsManager.getAdminUsername(), CredentialsManager.getAdminPassword())
WebUI.click(findTestObject('Login/loginSubmit'))
WebUI.delay(2)
verifyMenuEntryOpensAIPage()

WebUI.closeBrowser()

void verifyMenuEntryOpensAIPage() {
    WebUI.waitForElementClickable(findTestObject('AI/Menu/menu_ai'), 10)
    LocalizedText.verifyText(findTestObject('AI/Menu/menu_ai_label'), 'label_ai')
    WebUI.click(findTestObject('AI/Menu/menu_ai'))
    WebUI.waitForElementVisible(findTestObject('AI/Page_AI/input_connector_url'), 15)
    AiPage.verifyInApp()
    // The menu with the entry stays on the AI page
    WebUI.verifyElementVisible(findTestObject('AI/Menu/menu_ai'), FailureHandling.STOP_ON_FAILURE)
}

void logout() {
    WebUI.click(findTestObject('My_Account/Overview/Page_Accounts - PowerFolder/Icon_account'))
    WebUI.click(findTestObject('My_Account/Overview/Page_Accounts - PowerFolder/lang_Log out'))
    WebUI.delay(2)
}
