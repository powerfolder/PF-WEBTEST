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

// AI07 / PFS-6196: the AIs connected to the account
AiPage.requireConnectorOn()

String aiName = 'Katalon QA'

WebUI.callTestCase(findTestCase('My Account/Pre_test/Create Account'), [:], FailureHandling.STOP_ON_FAILURE)

// Not connected yet: no list
AiPage.open()
WebUI.verifyElementNotPresent(findTestObject('AI/Page_AI/list_connections'), 2, FailureHandling.STOP_ON_FAILURE)

// Connect like Claude or ChatGPT do: consent page, Allow
McpClient.connectSignedInAccount(aiName)

AiPage.open()
AiPage.verifyInApp()
WebUI.verifyElementVisible(findTestObject('AI/Page_AI/list_connections'), FailureHandling.STOP_ON_FAILURE)
List<String> connected = AiPage.listItems('ai_connections')
KeywordUtil.logInfo('Connected AIs: ' + connected)
WebUI.verifyEqual(connected.contains(aiName), true, FailureHandling.STOP_ON_FAILURE)

// "Manage in your profile under Devices"
WebUI.click(findTestObject('AI/Page_AI/link_manage_connections'))
WebUI.waitForElementVisible(findTestObject('AI/Page_Profile/table_devices'), 15)
WebUI.verifyMatch(WebUI.getUrl(), '.*/myaccount\\?tab=devices$', true, FailureHandling.STOP_ON_FAILURE)
WebUI.waitForElementVisible(findTestObject('AI/Page_Profile/row_device_ai'), 10)
WebUI.verifyElementVisible(findTestObject('AI/Page_Profile/row_device_ai'), FailureHandling.STOP_ON_FAILURE)

WebUI.closeBrowser()
