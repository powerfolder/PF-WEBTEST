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

// AI08 / PFS-6197: the notice "Connect an AI first"
AiPage.requireConnectorOn()

WebUI.callTestCase(findTestCase('My Account/Pre_test/Create Account'), [:], FailureHandling.STOP_ON_FAILURE)

AiPage.open()
WebUI.verifyElementNotPresent(findTestObject('AI/Page_AI/notice_connect_first'), 2, FailureHandling.STOP_ON_FAILURE)

AiPage.open('?connectFirst=true')
AiPage.verifyInApp()
LocalizedText.verifyText(findTestObject('AI/Page_AI/notice_connect_first'), 'ai_connect_first')

WebUI.closeBrowser()
