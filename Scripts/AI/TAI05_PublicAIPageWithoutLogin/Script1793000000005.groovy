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

// AI05 / PFS-6160, PFS-6196: /mcp for a visitor
AiPage.requireConnectorOn()

WebUI.openBrowser('')
WebUI.maximizeWindow()

AiPage.open()
WindowTitle.verify('AI connector')
AiPage.verifyPublic()

WebUI.click(findTestObject('AI/Page_AI/link_clients_page'))
WebUI.delay(2)
WebUI.verifyMatch(WebUI.getUrl(), '.*/download_client.*', true, FailureHandling.STOP_ON_FAILURE)

WebUI.closeBrowser()
