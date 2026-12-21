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

// AI02 / PFS-6160: the connector URL field and its Copy button
AiPage.requireConnectorOn()

WebUI.callTestCase(findTestCase('My Account/Pre_test/Create Account'), [:], FailureHandling.STOP_ON_FAILURE)
AiPage.open()

WebUI.verifyElementAttributeValue(findTestObject('AI/Page_AI/input_connector_url'), 'value', AiPage.mcpUrl(), 5,
    FailureHandling.STOP_ON_FAILURE)
WebUI.verifyElementHasAttribute(findTestObject('AI/Page_AI/input_connector_url'), 'readonly', 5,
    FailureHandling.STOP_ON_FAILURE)

WebUI.click(findTestObject('AI/Page_AI/button_copy_url'))
WebUI.delay(1)

WebUI.verifyEqual(AiPage.readClipboard(), AiPage.mcpUrl(), FailureHandling.STOP_ON_FAILURE)

WebUI.closeBrowser()
