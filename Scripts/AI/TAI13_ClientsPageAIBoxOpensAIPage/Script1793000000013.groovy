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

// AI13 / PFS-6154: the AI box on the clients page
AiPage.requireConnectorOn()

WebUI.openBrowser(GlobalVariable.URL)
WebUI.maximizeWindow()

WebUI.click(findTestObject('External links/Page_Login - PowerFolder/label_clients'))
WebUI.waitForElementVisible(findTestObject('AI/Page_Clients/heading_ai_and_apps'), 10)
LocalizedText.verifyText(findTestObject('AI/Page_Clients/heading_ai_and_apps'), 'label_ai_and_apps')
LocalizedText.verifyText(findTestObject('AI/Page_Clients/title_ai_connector'), 'label_ai_connector')
WebUI.verifyElementAttributeValue(findTestObject('AI/Page_Clients/button_open_ai'), 'href', AiPage.mcpUrl(), 5,
    FailureHandling.STOP_ON_FAILURE)

WebUI.click(findTestObject('AI/Page_Clients/button_open_ai'))
WebUI.waitForElementVisible(findTestObject('AI/Page_AI/input_connector_url'), 15)
AiPage.verifyPublic()

WebUI.closeBrowser()
