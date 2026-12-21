package ai

import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject

import com.kms.katalon.core.annotation.Keyword
import com.kms.katalon.core.model.FailureHandling
import com.kms.katalon.core.util.KeywordUtil
import com.kms.katalon.core.webui.driver.DriverFactory
import com.kms.katalon.core.webui.keyword.WebUiBuiltInKeywords as WebUI
import org.openqa.selenium.By
import org.openqa.selenium.Cookie
import org.openqa.selenium.JavascriptExecutor
import org.openqa.selenium.WebDriver
import org.openqa.selenium.WebElement
import org.openqa.selenium.interactions.Actions
import org.openqa.selenium.Keys

import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor

import credentials.CredentialsManager
import helpers.LocalizedText
import helpers.WindowTitle
import internal.GlobalVariable
import login.LoginHelper
import utils.AccountApi

/**
 * The AI page /mcp (PFS-6160, PFS-6185, PFS-6196): in the app for a signed-in user, a plain page for a visitor.
 */
public class AiPage {

    /** The entries of the AI clients in the order of the page; the last one is "Other MCP clients". */
    static final List<String> CLIENT_NAMES = ['ChatGPT', 'Claude', 'Claude Code', 'Mistral', 'VS Code (GitHub Copilot)',
        'Perplexity']

    private static final By CLIENT_ENTRIES = By.xpath("//details[contains(concat(' ',normalize-space(@class),' '),' pica-ai-client ')]")

    /** Why the AI tests cannot run on this server, or '' if the connector is on; null until checked once in this run. */
    private static String connectorOffReason = null

    /**
     * Stops the test with a clear message if the AI connector is switched off: then there is nothing to test.
     * Checked once per run in the web interface like an admin does it: Preferences > AI > Configure, checkbox
     * "Enable AI connector". The config API knows no entry for a setting left at its default (HTTP 404).
     */
    @Keyword
    static void requireConnectorOn() {
        if (connectorOffReason == null) {
            connectorOffReason = readConnectorSwitch()
        }
        if (connectorOffReason) {
            KeywordUtil.markFailedAndStop(connectorOffReason + ' - the AI tests need the AI connector on')
        }
    }

    /** Signs in as admin in a browser of its own, reads the switch and closes the browser again without saving. */
    private static String readConnectorSwitch() {
        WebUI.openBrowser(GlobalVariable.URL)
        try {
            WebUI.maximizeWindow()
            LoginHelper.enterCredentials(CredentialsManager.getAdminUsername(), CredentialsManager.getAdminPassword())
            WebUI.click(findTestObject('Login/loginSubmit'))
            WindowTitle.verify('Dashboard')
            WebUI.navigateToUrl(AccountApi.getServerUrl() + '/admin/preferences')
            if (!WebUI.waitForElementClickable(findTestObject('AI/Page_Preferences/button_configure_ai'), 15)) {
                return 'Preferences: no card "AI" on this server'
            }
            WebUI.click(findTestObject('AI/Page_Preferences/button_configure_ai'))
            if (!WebUI.waitForElementPresent(findTestObject('AI/Page_Preferences/checkbox_enable_ai_connector'), 15)) {
                return 'Preferences > AI: no checkbox "Enable AI connector"'
            }
            boolean on = WebUI.findWebElement(findTestObject('AI/Page_Preferences/checkbox_enable_ai_connector'), 5)
                .isSelected()
            KeywordUtil.logInfo('Preferences > AI: "Enable AI connector" is ' + (on ? 'on' : 'off'))
            WebUI.click(findTestObject('AI/Page_Preferences/button_cancel'), FailureHandling.OPTIONAL)
            return on ? '' : 'Preferences > AI: "Enable AI connector" is off on this server'
        } finally {
            WebUI.closeBrowser()
        }
    }

    @Keyword
    static String mcpUrl() {
        return AccountApi.getServerUrl() + '/mcp'
    }

    @Keyword
    static void open(String query = '') {
        WebUI.navigateToUrl(mcpUrl() + query)
        WebUI.waitForElementVisible(findTestObject('AI/Page_AI/input_connector_url'), 15)
    }

    /** The page inside the app: menu, example questions, connector URL and the steps of every AI client. */
    @Keyword
    static void verifyInApp() {
        WebUI.verifyMatch(WebUI.getUrl(), '.*/mcp(\\?.*)?$', true, FailureHandling.STOP_ON_FAILURE)
        WindowTitle.verifyAny(LocalizedText.get('label_ai'))
        WebUI.verifyElementPresent(findTestObject('AI/Menu/nav_menu'), 5, FailureHandling.STOP_ON_FAILURE)
        WebUI.verifyElementVisible(findTestObject('AI/Page_AI/list_examples'), FailureHandling.STOP_ON_FAILURE)
        WebUI.verifyEqual(driver().findElements(By.xpath("//ul[@id='ai_examples']/li")).size(), 3,
            FailureHandling.STOP_ON_FAILURE)
        verifyConnectorBox()
    }

    /** The page of a visitor: no menu and no example questions, but URL and steps. */
    @Keyword
    static void verifyPublic() {
        WebUI.verifyMatch(WebUI.getUrl(), '.*/mcp(\\?.*)?$', true, FailureHandling.STOP_ON_FAILURE)
        WebUI.verifyElementPresent(findTestObject('AI/Page_AI/logo_big'), 5, FailureHandling.STOP_ON_FAILURE)
        WebUI.verifyElementNotPresent(findTestObject('AI/Menu/nav_menu'), 2, FailureHandling.STOP_ON_FAILURE)
        WebUI.verifyElementNotPresent(findTestObject('AI/Page_AI/list_examples'), 2, FailureHandling.STOP_ON_FAILURE)
        verifyConnectorBox()
    }

    private static void verifyConnectorBox() {
        LocalizedText.verifyText(findTestObject('AI/Page_AI/heading_ai_connector'), 'label_ai_connector')
        WebUI.verifyElementAttributeValue(findTestObject('AI/Page_AI/input_connector_url'), 'value', mcpUrl(), 5,
            FailureHandling.STOP_ON_FAILURE)
        WebUI.verifyEqual(clientEntries().size(), CLIENT_NAMES.size() + 1, FailureHandling.STOP_ON_FAILURE)
    }

    /** The texts of the entries of a list of the page, by the id of the list. */
    @Keyword
    static List<String> listItems(String listId) {
        return driver().findElements(By.xpath("//ul[@id='" + listId + "']/li")).collect { it.getText().trim() }
    }

    @Keyword
    static List<WebElement> clientEntries() {
        return driver().findElements(CLIENT_ENTRIES)
    }

    /** The name in the summary of an entry, also while the entry is closed. */
    @Keyword
    static String clientName(WebElement entry) {
        return entry.findElement(By.tagName('summary')).getAttribute('textContent').replaceAll('\\s+', ' ').trim()
    }

    @Keyword
    static boolean isOpen(WebElement entry) {
        return entry.getAttribute('open') != null
    }

    /** Opens or closes an entry by keyboard: focus on its summary, then Enter. */
    @Keyword
    static void toggleByKeyboard(WebElement entry) {
        WebElement summary = entry.findElement(By.tagName('summary'))
        ((JavascriptExecutor) driver()).executeScript('arguments[0].focus()', summary)
        new Actions(driver()).sendKeys(Keys.ENTER).perform()
        WebUI.delay(1)
    }

    @Keyword
    static String readClipboard() {
        return Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor)
    }

    /** The visible text of the page, without the texts of closed or hidden elements. */
    @Keyword
    static String visibleText() {
        return WebUI.executeJavaScript('return document.body.innerText', null)
    }

    /** PFS-6201: the feature is called "AI" / "AI connector", no page says "AI assistant" any more. */
    @Keyword
    static void verifyNoAssistantWording() {
        WebUI.verifyNotMatch(visibleText(), '(?is).*\\b(AI|KI)[- ]?Assist(ant|ent).*', true, FailureHandling.STOP_ON_FAILURE)
    }

    /** Deletes only the session cookie (JSESSIONID, with a node suffix on a cluster); other cookies stay. */
    @Keyword
    static void deleteSessionCookie() {
        WebDriver driver = driver()
        // getCookies() is a Set: findAll keeps it a Set, so make the list explicitly
        List<Cookie> sessions = driver.manage().getCookies().findAll { it.getName().startsWith('JSESSIONID') }.toList()
        if (sessions.isEmpty()) {
            KeywordUtil.markFailedAndStop('No session cookie JSESSIONID found')
        }
        sessions.each { driver.manage().deleteCookieNamed(it.getName()) }
        KeywordUtil.logInfo('Deleted session cookie(s): ' + sessions*.getName().join(', '))
    }

    private static WebDriver driver() {
        return DriverFactory.getWebDriver()
    }
}
