# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Material 3 Carousel in Jetpack Compose

## Available Carousel APIs

Three carousel composables are available in `androidx.compose.material3.carousel`:

- **`HorizontalUncontainedCarousel`** -- Fixed-width items flowing past the screen edge, one item cut off at the end
- **`HorizontalMultiBrowseCarousel`** -- Adaptive sizing: shows multiple items if space permits, with large/small item variants
- **`HorizontalCenteredHeroCarousel`** -- Hero layout: one large centered item with smaller peek items on each side

All three require:
- `state: CarouselState` -- created via `rememberCarouselState { itemCount }`
- `content: @Composable CarouselItemScope.(itemIndex: Int) -> Unit` -- item content lambda

## Stability Status

**All carousel APIs are `@ExperimentalMaterial3Api`.**

- Available since `material3:1.4.0-alpha09` (uncontained/multi-browse initially), with `HorizontalCenteredHeroCarousel` added later
- Latest versions as of May 2026: `material3:1.4.0-alpha18` (alpha channel)
- **Not stable in any released version** (stable channel is 1.3.0)
- Requires `@OptIn(ExperimentalMaterial3Api::class)` to use

## API Signatures

### HorizontalUncontainedCarousel

```kotlin
@ExperimentalMaterial3Api
@Composable fun HorizontalUncontainedCarousel(
    state: CarouselState,
    itemWidth: Dp,
    modifier: Modifier = Modifier,
    itemSpacing: Dp = 0.dp,
    flingBehavior: TargetedFlingBehavior = CarouselDefaults.noSnapFlingBehavior(),
    userScrollEnabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable CarouselItemScope.(itemIndex: Int) -> Unit,
)
```

### HorizontalMultiBrowseCarousel

```kotlin
@ExperimentalMaterial3Api
@Composable fun HorizontalMultiBrowseCarousel(
    state: CarouselState,
    preferredItemWidth: Dp,
    modifier: Modifier = Modifier,
    itemSpacing: Dp = 0.dp,
    flingBehavior: TargetedFlingBehavior = CarouselDefaults.singleAdvanceFlingBehavior(state),
    userScrollEnabled: Boolean = true,
    minSmallItemWidth: Dp = CarouselDefaults.MinSmallItemSize (80.dp),
    maxSmallItemWidth: Dp = CarouselDefaults.MaxSmallItemSize (200.dp),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable CarouselItemScope.(itemIndex: Int) -> Unit,
)
```

### HorizontalCenteredHeroCarousel

```kotlin
@ExperimentalMaterial3Api
@Composable fun HorizontalCenteredHeroCarousel(
    state: CarouselState,
    modifier: Modifier = Modifier,
    heroMaxWidth: Dp = Dp.Unspecified,
    maxSmallItemSize: Dp = CarouselDefaults.MaxSmallItemSize,
    minSmallItemSize: Dp = CarouselDefaults.MinSmallItemSize,
    itemSpacing: Dp = 0.dp,
    flingBehavior: TargetedFlingBehavior = CarouselDefaults.singleAdvanceFlingBehavior(state),
    userScrollEnabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable CarouselItemScope.(itemIndex: Int) -> Unit,
)
```

## Snap / Fling Behavior

`CarouselDefaults` provides three `TargetedFlingBehavior` options:

- **`singleAdvanceFlingBehavior(state)`** (default for multi-browse/hero) -- snaps to one item at a time after fling
- **`multiBrowseFlingBehavior(state)`** -- allows flinging multiple items at once
- **`noSnapFlingBehavior()`** (default for uncontained) -- free scrolling with no snap

Custom `TargetedFlingBehavior` can be supplied for full control.

## Item Shapes & Customization

- Carousel composables do **not** apply shapes internally; shape customization is done via modifiers on the item content
- Common pattern: `Modifier.maskClip(MaterialTheme.shapes.extraLarge)` for rounded corners
- `contentPadding` controls spacing before first / after last item
- `itemSpacing` controls gap between adjacent items
- Item content is fully user-defined (images, text, cards, etc.)

## Fallback: HorizontalPager

If carousel stability is a concern, `HorizontalPager` from `androidx.compose.foundation.pager` is the stable fallback:

```kotlin
@Composable fun HorizontalPager(
    state: PagerState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    pageSize: PageSize = PageSize.Fill,
    beyondViewportPageCount: Int = 0,
    pageSpacing: Dp = 0.dp,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    flingBehavior: TargetedFlingBehavior = PagerDefaults.flingBehavior(state = state),
    userScrollEnabled: Boolean = true,
    reverseLayout: Boolean = false,
    key: ((index: Int) -> Any)? = null,
    snapPosition: SnapPosition = SnapPosition.Start,
    pageContent: @Composable PagerScope.(page: Int) -> Unit,
)
```

- **Stable** since Compose Foundation 1.4.0+
- Uses `rememberPagerState { itemCount }` for state
- Default `flingBehavior` provides snap-to-page behavior
- All pages have the same size (unlike carousel's adaptive sizing)
- For variable-size pages with snapping, use `snapFlingBehavior` with a custom `SnapLayoutInfoProvider`
- Has `Carousel` semantics role for accessibility (since 1.8.0)

## Recommendation

For production apps requiring stability, use **`HorizontalPager`** as the fallback. The Material 3 carousel APIs (`HorizontalUncontainedCarousel`, `HorizontalMultiBrowseCarousel`, `HorizontalCenteredHeroCarousel`) are still experimental as of May 2026 and may undergo API changes before stabilization.

## Source URLs

- [Carousel docs - Android Developers](https://developer.android.com/develop/ui/compose/components/carousel)
- [Carousel API reference - Android Developers](https://developer.android.com/reference/kotlin/androidx/compose/material3/carousel/package-summary)
- [HorizontalUncontainedCarousel - Composables.com](https://composables.com/docs/androidx.compose.material3/material3/components/HorizontalUncontainedCarousel)
- [HorizontalMultiBrowseCarousel - Composables.com](https://composables.com/docs/androidx.compose.material3/material3/components/HorizontalMultiBrowseCarousel)
- [HorizontalPager - Composables.com](https://composables.com/docs/androidx.compose.foundation/foundation/composable-functions/HorizontalPager)
- [M3 release notes - Android Developers](https://developer.android.com/jetpack/androidx/releases/compose-material3)
- [Stable channel versions - Android Developers](https://developer.android.com/jetpack/androidx/versions/stable-channel)
