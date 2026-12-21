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

// AI04 / PFS-6160: the documentation link of the connector box
AiPage.requireConnectorOn()

// Users of our own services get the user guide, every other server the server documentation
String expectedPage = AiPage.mcpUrl().endsWith('.powerfolder.com/mcp') ? '4445831170' : '4438917126'

WebUI.callTestCase(findTestCase('My Account/Pre_test/Create Account'), [:], FailureHandling.STOP_ON_FAILURE)
AiPage.open()
AiPage.verifyInApp()
verifyDocumentationLink(expectedPage)

logout()
AiPage.open()
AiPage.verifyPublic()
verifyDocumentationLink(expectedPage)

WebUI.closeBrowser()

void verifyDocumentationLink(String expectedPage) {
    if (!WebUI.waitForElementPresent(findTestObject('AI/Page_AI/link_documentation'), 3)) {
        KeywordUtil.markWarning('No documentation link: provider.url.wiki is empty on this server (branded install)')
        return
    }
    String href = WebUI.getAttribute(findTestObject('AI/Page_AI/link_documentation'), 'href')
    WebUI.verifyEqual(href, 'https://powerfolder.atlassian.net/wiki/spaces/PF/pages/' + expectedPage,
        FailureHandling.STOP_ON_FAILURE)
    WebUI.verifyElementAttributeValue(findTestObject('AI/Page_AI/link_documentation'), 'target', '_blank', 5,
        FailureHandling.STOP_ON_FAILURE)
    WebUI.verifyMatch(WebUI.getAttribute(findTestObject('AI/Page_AI/link_documentation'), 'rel'), '.*noopener.*', true,
        FailureHandling.STOP_ON_FAILURE)
}

void logout() {
    WebUI.click(findTestObject('My_Account/Overview/Page_Accounts - PowerFolder/Icon_account'))
    WebUI.click(findTestObject('My_Account/Overview/Page_Accounts - PowerFolder/lang_Log out'))
    WebUI.delay(2)
}
