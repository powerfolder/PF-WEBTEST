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

// AI03 / PFS-6185: the steps per AI client
AiPage.requireConnectorOn()

WebUI.callTestCase(findTestCase('My Account/Pre_test/Create Account'), [:], FailureHandling.STOP_ON_FAILURE)
AiPage.open()

List<WebElement> entries = AiPage.clientEntries()
List<String> names = entries.collect { AiPage.clientName(it) }
KeywordUtil.logInfo('AI clients on the page: ' + names)

// Order and names; the last entry is the one of the other clients, in the language of the page
WebUI.verifyEqual(names.size(), AiPage.CLIENT_NAMES.size() + 1, FailureHandling.STOP_ON_FAILURE)
WebUI.verifyEqual(names.take(AiPage.CLIENT_NAMES.size()), AiPage.CLIENT_NAMES, FailureHandling.STOP_ON_FAILURE)
WebUI.verifyEqual(LocalizedText.get('label_ai_client_other').contains(names.last()), true, FailureHandling.STOP_ON_FAILURE)

// All entries are closed when the page opens
entries.each { WebUI.verifyEqual(AiPage.isOpen(it), false, FailureHandling.STOP_ON_FAILURE) }

// A click on the name opens the steps, another click closes them
entries.each { WebElement entry ->
    WebElement summary = entry.findElement(By.tagName('summary'))
    summary.click()
    WebUI.delay(1)
    WebUI.verifyEqual(AiPage.isOpen(entry), true, FailureHandling.STOP_ON_FAILURE)
    WebUI.verifyEqual(entry.findElements(By.xpath('./*[not(self::summary)]')).any { it.isDisplayed() }, true,
        FailureHandling.STOP_ON_FAILURE)
    summary.click()
    WebUI.delay(1)
    WebUI.verifyEqual(AiPage.isOpen(entry), false, FailureHandling.STOP_ON_FAILURE)
}

// The same by keyboard: focus on the name, Enter
WebElement first = AiPage.clientEntries().first()
AiPage.toggleByKeyboard(first)
WebUI.verifyEqual(AiPage.isOpen(first), true, FailureHandling.STOP_ON_FAILURE)
AiPage.toggleByKeyboard(first)
WebUI.verifyEqual(AiPage.isOpen(first), false, FailureHandling.STOP_ON_FAILURE)

// The command for Claude Code contains the connector URL of this server
String command = WebUI.getAttribute(findTestObject('AI/Page_AI/code_claude_code'), 'textContent').replaceAll('\\s+', ' ').trim()
WebUI.verifyEqual(command, 'claude mcp add --transport http powerfolder ' + AiPage.mcpUrl(), FailureHandling.STOP_ON_FAILURE)

WebUI.closeBrowser()
