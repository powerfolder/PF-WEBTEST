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

// AI09 / PFS-6196: /mcp with "keep me logged in" after the session cookie is gone
AiPage.requireConnectorOn()

WebUI.callTestCase(findTestCase('My Account/Pre_test/Create Account - keep me logged in'), [:], FailureHandling.STOP_ON_FAILURE)

AiPage.open()
AiPage.verifyInApp()

AiPage.deleteSessionCookie()

AiPage.open()
AiPage.verifyInApp()

// The app goes on with the new session
WebUI.click(findTestObject('AI/Menu/menu_ai'))
WebUI.waitForElementVisible(findTestObject('AI/Page_AI/input_connector_url'), 15)
AiPage.verifyInApp()

WebUI.closeBrowser()
