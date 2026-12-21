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

// AI11 / PFS-6196: "Connect AI" on Profile > Devices
AiPage.requireConnectorOn()

WebUI.callTestCase(findTestCase('My Account/Pre_test/Create Account'), [:], FailureHandling.STOP_ON_FAILURE)

WebUI.click(findTestObject('My_Account/Overview/Page_Accounts - PowerFolder/Icon_account'))
WebUI.click(findTestObject('My_Account/Overview/Page_Accounts - PowerFolder/My_account'))
WebUI.click(findTestObject('My_Account/Detail/Page_Profile - PowerFolder/a_Devices'))

WebUI.waitForElementVisible(findTestObject('AI/Page_Profile/button_connect_ai'), 10)
LocalizedText.verifyText(findTestObject('AI/Page_Profile/button_connect_ai'), 'action_connect_ai')
WebUI.click(findTestObject('AI/Page_Profile/button_connect_ai'))
WebUI.waitForElementVisible(findTestObject('AI/Page_AI/input_connector_url'), 15)
AiPage.verifyInApp()

// The link of the AI page to the devices opens that tab directly
WebUI.navigateToUrl(AccountApi.getServerUrl() + '/myaccount?tab=devices')
WebUI.waitForElementVisible(findTestObject('AI/Page_Profile/button_connect_ai'), 15)
WebUI.verifyElementVisible(findTestObject('AI/Page_Profile/table_devices'), FailureHandling.STOP_ON_FAILURE)

WebUI.closeBrowser()
