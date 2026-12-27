@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.nicos.pokedex_compose.presentation.pokemon_details_screen

import android.annotation.SuppressLint
import android.util.Log
import androidx.activity.SystemBarStyle
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil3.asDrawable
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.CachePolicy
import coil3.request.placeholder
import coil3.request.error
import coil3.request.fallback
import com.nicos.percentageswithanimationcompose.LinearPercentage
import com.nicos.percentageswithanimationcompose.enums.LeftAndRightText
import com.nicos.pokedex_compose.presentation.generic_compose_views.CustomToolbar
import com.nicos.pokedex_compose.presentation.generic_compose_views.ShowDialog
import com.nicos.pokedex_compose.presentation.pokemon_details_screen.models.PokemonDetailsDataModel
import com.nicos.pokedex_compose.presentation.pokemon_details_screen.models.PokemonDetailsViewTypes
import com.nicos.pokedex_compose.utils.extensions.colorToInt
import com.nicos.pokedex_compose.utils.extensions.getProgressDrawable
import com.nicos.pokedex_compose.utils.extensions.upperCaseFirstLetter
import kotlinx.coroutines.Dispatchers

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun SharedTransitionScope.PokemonDetailsScreen(
    url: String,
    imageUrl: String,
    name: String,
    animatedVisibilityScope: AnimatedVisibilityScope,
    changeSystemBarStyle: (SystemBarStyle) -> Unit,
    backButton: () -> Unit,
    pokemonDetailsViewModel: PokemonDetailsViewModel = hiltViewModel()
) {
    val color = remember {
        mutableIntStateOf(-1)
    }
    LaunchedEffect(url, name) {
        pokemonDetailsViewModel.requestToFetchPokemonDetails(
            url = url,
            imageUrl = imageUrl,
            name = name
        )
        pokemonDetailsViewModel.offline(imageUrl = imageUrl, name = name)
    }
    Scaffold(
        topBar = {
            CustomToolbar(
                title = stringResource(com.nicos.pokedex_compose.R.string.pokemon_details),
                color = Color(color = color.intValue),
                backButton = backButton
            )
        }) { paddingValues ->
        DetailsScreen(
            paddingValues = paddingValues,
            pokemonDetailsViewModel = pokemonDetailsViewModel,
            animatedVisibilityScope = animatedVisibilityScope,
            color = color
        )
    }

    LaunchedEffect(Unit) {
        changeSystemBarStyle(SystemBarStyle.dark(color.intValue))
    }
}

@Composable
fun SharedTransitionScope.DetailsScreen(
    paddingValues: PaddingValues,
    pokemonDetailsViewModel: PokemonDetailsViewModel,
    animatedVisibilityScope: AnimatedVisibilityScope,
    color: MutableIntState,
) {
    val state = pokemonDetailsViewModel.pokemonDetailsState.collectAsState().value
    val pokemonDetailsDataModelList = state.pokemonDetailsDataModelList

    if (!state.error.isNullOrEmpty()) ShowDialog(
        title = stringResource(com.nicos.pokedex_compose.R.string.error),
        message = state.error
    )

    Box(modifier = Modifier.background(Color(color.intValue))) {
        LazyColumn(modifier = Modifier.padding(top = paddingValues.calculateTopPadding())) {
            items(pokemonDetailsDataModelList) { pokemonDetailsDataModel ->
                when (pokemonDetailsDataModel.pokemonDetailsViewTypes) {
                    PokemonDetailsViewTypes.IMAGE_AND_NAME_VIEW_TYPE -> {
                        ImageAndName(
                            pokemonDetailsDataModel = pokemonDetailsDataModel,
                            animatedVisibilityScope = animatedVisibilityScope,
                            color = color,
                        )
                    }

                    else -> {
                        StatView(pokemonDetailsViewModel = pokemonDetailsDataModel, color = color)
                    }
                }
            }
        }
    }
}

@Composable
fun SharedTransitionScope.ImageAndName(
    pokemonDetailsDataModel: PokemonDetailsDataModel,
    animatedVisibilityScope: AnimatedVisibilityScope,
    color: MutableIntState,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    Box {
        Box(
            modifier = Modifier
                .height(70.dp)
                .fillMaxWidth()
                .clip(
                    shape = RoundedCornerShape(
                        topStart = 50.dp,
                        topEnd = 50.dp,
                    )
                )
                .align(Alignment.BottomCenter)
                .background(Color.Black)
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context = context).apply {
                    data(pokemonDetailsDataModel.imageUrl)
                    placeholder(getProgressDrawable(context))
                    error(android.R.drawable.stat_notify_error)
                    fallback(android.R.drawable.stat_notify_error)
                    memoryCachePolicy(CachePolicy.ENABLED)
                    diskCachePolicy(CachePolicy.ENABLED)
                    networkCachePolicy(CachePolicy.ENABLED)
                }.build(),
                contentDescription = null,
                contentScale = ContentScale.None,
                onSuccess = { success ->
                    val drawable = success.result.image.asDrawable(resources)
                    color.intValue = drawable.colorToInt(context)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .sharedElement(
                        sharedContentState = rememberSharedContentState(
                            key = pokemonDetailsDataModel.imageUrl ?: ""
                        ),
                        animatedVisibilityScope = animatedVisibilityScope,
                    )
            )
            Spacer(modifier = Modifier.padding(top = 15.dp))
            Text(
                text = pokemonDetailsDataModel.name?.upperCaseFirstLetter() + " " + (pokemonDetailsDataModel.weight
                    ?: 0) / 10.0 + stringResource(
                    com.nicos.pokedex_compose.R.string.kg
                ),
                style = TextStyle(color = Color.White, fontSize = 21.sp),
            )
            Spacer(modifier = Modifier.padding(bottom = 5.dp))
        }
    }
}

@Composable
fun StatView(
    pokemonDetailsViewModel: PokemonDetailsDataModel,
    color: MutableIntState,
) {
    Box(
        modifier = Modifier
            .background(Color.Black)
    ) {
        Column {
            Text(
                text = pokemonDetailsViewModel.statsUi?.statName?.upperCaseFirstLetter() ?: "",
                style = TextStyle(color = Color.White, fontSize = 19.sp),
                modifier = Modifier.padding(
                    start = 15.dp,
                    top = 15.dp,
                    bottom = 15.dp
                )
            )
            LinearPercentage(
                currentPercentage = pokemonDetailsViewModel.statsUi?.baseStat?.toFloat()
                    ?: 0.0F,
                maxPercentage = pokemonDetailsViewModel.maxValue?.toFloat() ?: 200F,
                heightPercentageBackground = 25,
                heightPercentage = 25,
                roundedCornerShapeValue = 16,
                horizontalPadding = 15,
                colorPercentageBackground = Color.LightGray,
                colorPercentage = Color(color.intValue),
                startTextStyle = TextStyle(color = Color(color.intValue), fontSize = 19.sp),
                endTextStyle = TextStyle(color = Color(color.intValue), fontSize = 19.sp),
                leftAndRightText = LeftAndRightText.LEFT_ONLY
            )
        }
    }
}

