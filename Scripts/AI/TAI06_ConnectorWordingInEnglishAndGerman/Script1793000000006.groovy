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

// AI06 / PFS-6201: the wording of the feature in English and German
AiPage.requireConnectorOn()

// A visitor has no account language: the page takes ?lang=
WebUI.openBrowser('')
WebUI.maximizeWindow()

['en', 'de'].eachWithIndex { String lang, int index ->
    AiPage.open('?lang=' + lang)
    WebUI.verifyElementText(findTestObject('AI/Page_AI/heading_ai_connector'), LocalizedText.get('label_ai_connector')[index],
        FailureHandling.STOP_ON_FAILURE)
    AiPage.verifyNoAssistantWording()

    WebUI.navigateToUrl(AccountApi.getServerUrl() + '/download_client?lang=' + lang)
    WebUI.waitForElementVisible(findTestObject('AI/Page_Clients/heading_ai_and_apps'), 10)
    WebUI.verifyElementText(findTestObject('AI/Page_Clients/heading_ai_and_apps'), LocalizedText.get('label_ai_and_apps')[index],
        FailureHandling.STOP_ON_FAILURE)
    WebUI.verifyElementText(findTestObject('AI/Page_Clients/title_ai_connector'), LocalizedText.get('label_ai_connector')[index],
        FailureHandling.STOP_ON_FAILURE)
    AiPage.verifyNoAssistantWording()
}

WebUI.closeBrowser()

// Inside the app the language of the account counts: German
WebUI.callTestCase(findTestCase('My Account/Pre_test/Create Account'), [:], FailureHandling.STOP_ON_FAILURE)
WebUI.click(findTestObject('My_Account/Overview/Page_Accounts - PowerFolder/Icon_account'))
WebUI.click(findTestObject('My_Account/Overview/Page_Accounts - PowerFolder/My_account'))
WebUI.click(findTestObject('My_Account/Overview/Page_Profile - PowerFolder/Change_Language'))
WebUI.selectOptionByValue(findTestObject('My_Account/Overview/Page_Profile - PowerFolder/Select Langue'), 'de', false)
WebUI.click(findTestObject('My_Account/Overview/Page_Accounts - PowerFolder/Page_Profile - PowerFolder/button_Change_langue'))
WebUI.delay(2)

// The menu label "KI" after the reload shows that the account language is German now
WebUI.refresh()
WebUI.waitForElementClickable(findTestObject('AI/Menu/menu_ai'), 10)
WebUI.verifyElementText(findTestObject('AI/Menu/menu_ai_label'), LocalizedText.get('label_ai')[1], FailureHandling.STOP_ON_FAILURE)
WebUI.click(findTestObject('AI/Menu/menu_ai'))
WebUI.waitForElementVisible(findTestObject('AI/Page_AI/input_connector_url'), 15)
WebUI.verifyElementText(findTestObject('AI/Page_AI/heading_ai_connector'), LocalizedText.get('label_ai_connector')[1],
    FailureHandling.STOP_ON_FAILURE)
AiPage.verifyNoAssistantWording()

WebUI.closeBrowser()
