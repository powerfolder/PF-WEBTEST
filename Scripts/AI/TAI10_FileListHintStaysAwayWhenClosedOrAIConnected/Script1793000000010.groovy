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

// AI10 / PFS-6196: the hint to the AI page above the file list
AiPage.requireConnectorOn()

WebUI.callTestCase(findTestCase('My Account/Pre_test/Create Account'), [:], FailureHandling.STOP_ON_FAILURE)

// Without a connected AI the hint is shown and the table makes room for it
openFolders()
WebUI.waitForElementVisible(findTestObject('AI/Page_Folders/hint_ai'), 10)
LocalizedText.verifyText(findTestObject('AI/Page_Folders/hint_ai_link'), 'ai_hint_files')
WebUI.verifyMatch(tableClass(), '.*\\bpica-table-scroll-with-nav\\b.*', true, FailureHandling.STOP_ON_FAILURE)

// The hint leads to the AI page
WebUI.click(findTestObject('AI/Page_Folders/hint_ai_link'))
WebUI.waitForElementVisible(findTestObject('AI/Page_AI/input_connector_url'), 15)
AiPage.verifyInApp()

// Closed, it stays away in this browser, also after a reload
openFolders()
WebUI.waitForElementVisible(findTestObject('AI/Page_Folders/hint_ai'), 10)
WebUI.click(findTestObject('AI/Page_Folders/hint_ai_close'))
WebUI.waitForElementNotVisible(findTestObject('AI/Page_Folders/hint_ai'), 5)
WebUI.verifyNotMatch(tableClass(), '.*\\bpica-table-scroll-with-nav\\b.*', true, FailureHandling.STOP_ON_FAILURE)
WebUI.refresh()
WebUI.delay(3)
WebUI.verifyElementNotVisible(findTestObject('AI/Page_Folders/hint_ai'), FailureHandling.STOP_ON_FAILURE)

// With a connected AI the page has no hint, also where it was never closed
McpClient.connectSignedInAccount('Katalon QA')
openFolders()
WebUI.executeJavaScript("Object.keys(localStorage).filter(function (k) { return k.indexOf('ai-hint-closed-') === 0 })" +
    ".forEach(function (k) { localStorage.removeItem(k) })", null)
WebUI.refresh()
WebUI.delay(3)
WebUI.verifyElementNotPresent(findTestObject('AI/Page_Folders/hint_ai'), 3, FailureHandling.STOP_ON_FAILURE)

WebUI.closeBrowser()

void openFolders() {
    WebUI.navigateToUrl(AccountApi.getServerUrl() + '/files')
    WebUI.waitForElementPresent(findTestObject('AI/Menu/nav_menu'), 15)
    WebUI.delay(2)
}

String tableClass() {
    return WebUI.executeJavaScript("return document.getElementById('files_files_table').className", null)
}
