/*
 * Copyright 2026-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package biz.paluch.dap.ui

import com.intellij.driver.sdk.invokeAction
import com.intellij.driver.sdk.ui.components.common.ideFrame
import com.intellij.driver.sdk.ui.components.common.toolWindow
import com.intellij.driver.sdk.ui.shouldBe
import com.intellij.driver.sdk.waitForIndicators
import com.intellij.ide.starter.ci.CIServer
import com.intellij.ide.starter.ci.NoCIServer
import com.intellij.ide.starter.di.di
import com.intellij.ide.starter.driver.engine.runIdeWithDriver
import com.intellij.ide.starter.models.IdeInfo
import com.intellij.ide.starter.models.TestCase
import com.intellij.ide.starter.plugins.PluginConfigurator
import com.intellij.ide.starter.project.LocalProjectInfo
import com.intellij.ide.starter.runner.Starter
import com.intellij.platform.testFramework.teamCity.TeamCityReporter
import com.intellij.tools.ide.starter.product.idea.ultimate.IdeaUltimate
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.fail
import org.junit.jupiter.api.io.TempDir
import org.kodein.di.DI
import org.kodein.di.bindSingleton
import java.nio.file.Files
import java.nio.file.Path
import kotlin.time.Duration.Companion.minutes

/**
 * UI tests for the Upgrade Plan tool window.
 *
 * @author Mark Paluch
 */
class UpgradePlanToolWindowUiTests {

	@TempDir
	lateinit var projectDir: Path

	init {
		di = DI {
			extend(di)
			bindSingleton<CIServer>(overrides = true) {
				object : CIServer by NoCIServer {
					override fun reportTestFailure(
						testName: String, message: String, details: String, linkToLogs: String?,
						kind: TeamCityReporter.SyntheticTestKind, generifyTestName: Boolean
					) {
						if (details.contains("biz.paluch.dap")) {
							fail { "$testName fails: $message. \n$details" }
						}
					}
				}
			}
		}
	}

	@Test
	fun emptyPlanOffersUpgradeDependencies() {

		val screenshots = Files.createDirectories(
			Path.of(System.getProperty("ui.test.screenshots.path", "build/reports/ui-test-screenshots")).toAbsolutePath()
		)
		javaClass.getResourceAsStream("/projects/maven-simple/pom.xml")!!
			.use { Files.copy(it, projectDir.resolve("pom.xml")) }

		Starter.newContext(
			testName = "upgradePlanToolWindow",
			TestCase(IdeInfo.IdeaUltimate, LocalProjectInfo(projectDir))
				.withVersion(checkNotNull(System.getProperty("ide.test.version")))
		).apply {
			PluginConfigurator(this).installPluginFromPath(Path.of(checkNotNull(System.getProperty("path.to.build.plugin"))))
			applyVMOptionsPatch {
				addSystemProperty("idea.trust.all.projects", true)
				addSystemProperty("ide.show.tips.on.startup.default.value", false)
			}
		}.runIdeWithDriver().useDriverAndCloseIde {
			waitForIndicators(5.minutes)
			invokeAction("ActivateUpgradePlanToolWindow")

			ideFrame {
				toolWindow("Upgrade Plan") {
					try {
						shouldBe("Empty plan should offer to upgrade dependencies") {
							hasText("No dependency upgrades planned.") && hasText("Upgrade dependencies…")
						}
					} finally {
						driver.takeScreenshot(screenshots.resolve("upgrade-plan-empty").toString())
					}
				}
			}
		}
	}

}
