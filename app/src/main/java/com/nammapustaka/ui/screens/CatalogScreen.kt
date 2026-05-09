package com.nammapustaka.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.nammapustaka.data.entities.Book
import com.nammapustaka.data.entities.BookCategory
import com.nammapustaka.data.entities.UserRole
import com.nammapustaka.viewmodel.BookViewModel

// Design tokens (duplicated here so CatalogScreen compiles standalone)
private val NpBackground   = Color(0xFFF7F7F8)
private val NpSurface      = Color(0xFFFFFFFF)
private val NpBorder       = Color(0xFFE5E5E7)
private val NpTextPrimary  = Color(0xFF0F0F10)
private val NpTextSecond   = Color(0xFF6B6B72)
private val NpTextTertiary = Color(0xFFAEAEB8)
private val NpAccent       = Color(0xFF5E5CE6)
private val NpAccentSoft   = Color(0xFFEEEDFD)
private val NpGreen        = Color(0xFF1AA251)
private val NpGreenSoft    = Color(0xFFE3F8EC)
private val NpRed          = Color(0xFFD93526)
private val NpRedSoft      = Color(0xFFFDECEA)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    role: UserRole,
    userName: String,
    onBookClick: (Long) -> Unit,
    onAddBookClick: () -> Unit,
    onLibrarianDashClick: () -> Unit = {},
    vm: BookViewModel = hiltViewModel()
) {
    val books       by vm.books.collectAsState()
    val query       by vm.searchQuery.collectAsState()
    val selectedCat by vm.selectedCategory.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NpBackground)
    ) {
        // ── Top bar ──────────────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(NpSurface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "ನಮ್ಮ ಪುಸ್ತಕ",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = NpTextPrimary,
                        letterSpacing = (-0.3).sp
                    )
                    Text(
                        "Hi, $userName",
                        style = MaterialTheme.typography.bodySmall,
                        color = NpTextSecond
                    )
                }

                if (role == UserRole.LIBRARIAN) {
                    // Dashboard button
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(NpAccentSoft)
                            .clickable(onClick = onLibrarianDashClick)
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Dashboard, null, Modifier.size(14.dp), tint = NpAccent)
                            Text("Dashboard", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = NpAccent)
                        }
                    }
                    // Add book button
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(NpAccent)
                            .clickable(onClick = onAddBookClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, null, Modifier.size(18.dp), tint = Color.White)
                    }
                }
            }

            // Search bar
            OutlinedTextField(
                value = query,
                onValueChange = vm::onSearchQueryChanged,
                placeholder = { Text("Search title or author…", color = NpTextTertiary, style = MaterialTheme.typography.bodyMedium) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp),
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                leadingIcon = { Icon(Icons.Default.Search, null, Modifier.size(18.dp), tint = NpTextSecond) },
                trailingIcon = {
                    if (query.isNotBlank()) {
                        IconButton(onClick = { vm.onSearchQueryChanged("") }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Close, null, Modifier.size(14.dp), tint = NpTextSecond)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NpAccent,
                    unfocusedBorderColor = NpBorder,
                    cursorColor = NpAccent,
                    unfocusedContainerColor = NpBackground,
                    focusedContainerColor = NpSurface
                )
            )

            // Category filter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CategoryChip(
                    label = "All",
                    selected = selectedCat == null,
                    onClick = { vm.onCategorySelected(null) }
                )
                BookCategory.entries.forEach { cat ->
                    CategoryChip(
                        label = cat.name.lowercase().replaceFirstChar { it.uppercase() },
                        selected = selectedCat == cat,
                        onClick = { vm.onCategorySelected(cat) }
                    )
                }
            }
        }

        // Subtle divider
        HorizontalDivider(color = NpBorder, thickness = 0.8.dp)

        if (books.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        Modifier.size(72.dp).clip(RoundedCornerShape(20.dp)).background(NpAccentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.SearchOff, null, Modifier.size(36.dp), tint = NpAccent)
                    }
                    Text("No books found", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = NpTextPrimary)
                    if (query.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(NpAccentSoft)
                                .clickable { vm.onSearchQueryChanged("") }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text("Clear search", style = MaterialTheme.typography.labelMedium, color = NpAccent)
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(160.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(books, key = { it.bookId }) { book ->
                    BookCard(book = book, vm = vm, onClick = { onBookClick(book.bookId) })
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) NpAccentSoft else NpBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) NpAccent else NpTextSecond
        )
    }
}

@Composable
fun BookCard(book: Book, vm: BookViewModel = hiltViewModel(), onClick: () -> Unit) {
    // Fetch borrower name reactively when the book is not available
    var borrowerName by remember(book.bookId, book.isAvailable) { mutableStateOf<String?>(null) }
    LaunchedEffect(book.bookId, book.isAvailable) {
        borrowerName = if (!book.isAvailable) vm.getBorrowerName(book.bookId) else null
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = NpSurface,
        border = androidx.compose.foundation.BorderStroke(0.8.dp, NpBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            // Cover image area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .background(NpAccentSoft),
                contentAlignment = Alignment.Center
            ) {
                val coverModel = book.coverImageUrl.takeIf { it.isNotBlank() }
                    ?: book.coverImagePath.takeIf { it.isNotBlank() }

                if (coverModel != null) {
                    AsyncImage(
                        model = coverModel,
                        contentDescription = book.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(Icons.Default.AutoStories, null, Modifier.size(40.dp), tint = NpAccent)
                }

                // Availability pill (and borrower name when not available)
                Column(
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (book.isAvailable) NpGreenSoft.copy(alpha = 0.95f)
                                else NpRedSoft.copy(alpha = 0.95f)
                            )
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (book.isAvailable) "Free" else "Out",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (book.isAvailable) NpGreen else NpRed
                        )
                    }
                    // Show borrower name below the Out badge
                    if (!book.isAvailable && borrowerName != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = borrowerName!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Book info
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    book.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = NpTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )
                Text(
                    book.author,
                    style = MaterialTheme.typography.bodySmall,
                    color = NpTextSecond,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (book.ratingCount > 0) {
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Default.Star, null, Modifier.size(11.dp), tint = Color(0xFFF5A623))
                        Text(
                            "${"%.1f".format(book.averageRating)}  ·  ${book.ratingCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NpTextSecond
                        )
                    }
                }
            }
        }
    }
}