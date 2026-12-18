/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.product.navigation.control.menu.internal.util.test;

import com.liferay.arquillian.extension.junit.bridge.junit.Arquillian;
import com.liferay.layout.page.template.model.LayoutPageTemplateEntry;
import com.liferay.layout.page.template.service.LayoutPageTemplateEntryLocalService;
import com.liferay.layout.test.util.LayoutTestUtil;
import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.model.GroupConstants;
import com.liferay.portal.kernel.model.Layout;
import com.liferay.portal.kernel.service.CompanyLocalService;
import com.liferay.portal.kernel.service.GroupLocalService;
import com.liferay.portal.kernel.service.LayoutLocalService;
import com.liferay.portal.kernel.test.rule.AggregateTestRule;
import com.liferay.portal.kernel.test.rule.DeleteAfterTestRun;
import com.liferay.portal.kernel.test.util.GroupTestUtil;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.test.util.TestPropsValues;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.HashMapDictionaryBuilder;
import com.liferay.portal.kernel.util.WebKeys;
import com.liferay.portal.test.rule.FeatureFlag;
import com.liferay.portal.test.rule.Inject;
import com.liferay.portal.test.rule.LiferayIntegrationTestRule;
import com.liferay.portal.test.rule.PermissionCheckerMethodTestRule;
import com.liferay.product.navigation.control.menu.BaseProductNavigationControlMenuEntry;
import com.liferay.product.navigation.control.menu.ProductNavigationControlMenuCategory;
import com.liferay.product.navigation.control.menu.ProductNavigationControlMenuEntry;
import com.liferay.product.navigation.control.menu.util.ProductNavigationControlMenuEntryRegistry;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import org.osgi.framework.BundleContext;
import org.osgi.framework.FrameworkUtil;
import org.osgi.framework.ServiceRegistration;

import org.springframework.mock.web.MockHttpServletRequest;

/**
 * @author Mario Leandro
 */
@RunWith(Arquillian.class)
public class ProductNavigationControlMenuEntryRegistryTest {

	@ClassRule
	@Rule
	public static final AggregateTestRule aggregateTestRule =
		new AggregateTestRule(
			new LiferayIntegrationTestRule(),
			PermissionCheckerMethodTestRule.INSTANCE);

	@Before
	public void setUp() throws Exception {
		String categoryKey = RandomTestUtil.randomString();

		_productNavigationControlMenuCategory =
			new ProductNavigationControlMenuCategory() {

				@Override
				public String getKey() {
					return categoryKey;
				}

				@Override
				public boolean hasAccessPermission(
					HttpServletRequest httpServletRequest) {

					return true;
				}

			};

		_cmsProductNavigationControlMenuEntry =
			new TestProductNavigationControlMenuEntry(
				RandomTestUtil.randomString());
		_productNavigationControlMenuEntry =
			new TestProductNavigationControlMenuEntry(
				RandomTestUtil.randomString());

		BundleContext bundleContext = FrameworkUtil.getBundle(
			ProductNavigationControlMenuEntryRegistryTest.class
		).getBundleContext();

		_cmsServiceRegistration = bundleContext.registerService(
			ProductNavigationControlMenuEntry.class,
			_cmsProductNavigationControlMenuEntry,
			HashMapDictionaryBuilder.<String, Object>put(
				"product.navigation.control.menu.category.key", categoryKey
			).put(
				"product.navigation.control.menu.entry.cms", true
			).put(
				"product.navigation.control.menu.entry.order", 100
			).build());
		_serviceRegistration = bundleContext.registerService(
			ProductNavigationControlMenuEntry.class,
			_productNavigationControlMenuEntry,
			HashMapDictionaryBuilder.<String, Object>put(
				"product.navigation.control.menu.category.key", categoryKey
			).put(
				"product.navigation.control.menu.entry.order", 200
			).build());
	}

	@After
	public void tearDown() {
		_cmsServiceRegistration.unregister();
		_serviceRegistration.unregister();
	}

	@FeatureFlag("LPD-88120")
	@Test
	public void testGetProductNavigationControlMenuEntries() throws Exception {
		_layout = LayoutTestUtil.addTypeContentLayout(
			_groupLocalService.getGroup(
				TestPropsValues.getCompanyId(), GroupConstants.CMS));

		Assert.assertEquals(
			Arrays.asList(
				_cmsProductNavigationControlMenuEntry,
				_productNavigationControlMenuEntry),
			_productNavigationControlMenuEntryRegistry.
				getProductNavigationControlMenuEntries(
					_productNavigationControlMenuCategory,
					_getHttpServletRequest(_layout)));

		_setMasterLayout("cms-master");

		Assert.assertEquals(
			Collections.singletonList(_cmsProductNavigationControlMenuEntry),
			_productNavigationControlMenuEntryRegistry.
				getProductNavigationControlMenuEntries(
					_productNavigationControlMenuCategory,
					_getHttpServletRequest(_layout)));
		Assert.assertEquals(
			Arrays.asList(
				_cmsProductNavigationControlMenuEntry,
				_productNavigationControlMenuEntry),
			_productNavigationControlMenuEntryRegistry.
				getProductNavigationControlMenuEntries(
					_productNavigationControlMenuCategory,
					_getHttpServletRequest(_layout.fetchDraftLayout())));

		_group = GroupTestUtil.addGroup();

		Assert.assertEquals(
			Arrays.asList(
				_cmsProductNavigationControlMenuEntry,
				_productNavigationControlMenuEntry),
			_productNavigationControlMenuEntryRegistry.
				getProductNavigationControlMenuEntries(
					_productNavigationControlMenuCategory,
					_getHttpServletRequest(
						LayoutTestUtil.addTypeContentLayout(_group))));
	}

	@Test
	public void testGetProductNavigationControlMenuEntriesWithFeatureFlagDisabled()
		throws Exception {

		_layout = LayoutTestUtil.addTypeContentLayout(
			_groupLocalService.getGroup(
				TestPropsValues.getCompanyId(), GroupConstants.CMS));

		_setMasterLayout("cms-master");

		Assert.assertEquals(
			Arrays.asList(
				_cmsProductNavigationControlMenuEntry,
				_productNavigationControlMenuEntry),
			_productNavigationControlMenuEntryRegistry.
				getProductNavigationControlMenuEntries(
					_productNavigationControlMenuCategory,
					_getHttpServletRequest(_layout)));
	}

	private HttpServletRequest _getHttpServletRequest(Layout layout)
		throws Exception {

		MockHttpServletRequest mockHttpServletRequest =
			new MockHttpServletRequest();

		ThemeDisplay themeDisplay = new ThemeDisplay();

		themeDisplay.setCompany(
			_companyLocalService.getCompany(TestPropsValues.getCompanyId()));
		themeDisplay.setLayout(layout);
		themeDisplay.setScopeGroupId(layout.getGroupId());

		mockHttpServletRequest.setAttribute(
			WebKeys.THEME_DISPLAY, themeDisplay);

		return mockHttpServletRequest;
	}

	private void _setMasterLayout(String layoutPageTemplateEntryKey)
		throws Exception {

		LayoutPageTemplateEntry layoutPageTemplateEntry =
			_layoutPageTemplateEntryLocalService.fetchLayoutPageTemplateEntry(
				_layout.getGroupId(), layoutPageTemplateEntryKey);

		_layout = _layoutLocalService.updateMasterLayoutPageTemplateEntryERC(
			_layout.getGroupId(), _layout.isPrivateLayout(),
			_layout.getLayoutId(),
			layoutPageTemplateEntry.getExternalReferenceCode());
	}

	private ProductNavigationControlMenuEntry
		_cmsProductNavigationControlMenuEntry;
	private ServiceRegistration<ProductNavigationControlMenuEntry>
		_cmsServiceRegistration;

	@Inject
	private CompanyLocalService _companyLocalService;

	@DeleteAfterTestRun
	private Group _group;

	@Inject
	private GroupLocalService _groupLocalService;

	@DeleteAfterTestRun
	private Layout _layout;

	@Inject
	private LayoutLocalService _layoutLocalService;

	@Inject
	private LayoutPageTemplateEntryLocalService
		_layoutPageTemplateEntryLocalService;

	private ProductNavigationControlMenuCategory
		_productNavigationControlMenuCategory;
	private ProductNavigationControlMenuEntry
		_productNavigationControlMenuEntry;

	@Inject
	private ProductNavigationControlMenuEntryRegistry
		_productNavigationControlMenuEntryRegistry;

	private ServiceRegistration<ProductNavigationControlMenuEntry>
		_serviceRegistration;

	private static class TestProductNavigationControlMenuEntry
		extends BaseProductNavigationControlMenuEntry {

		@Override
		public String getKey() {
			return _key;
		}

		@Override
		public String getLabel(Locale locale) {
			return null;
		}

		@Override
		public String getURL(HttpServletRequest httpServletRequest) {
			return null;
		}

		@Override
		public boolean isShow(HttpServletRequest httpServletRequest) {
			return true;
		}

		private TestProductNavigationControlMenuEntry(String key) {
			_key = key;
		}

		private final String _key;

	}

}