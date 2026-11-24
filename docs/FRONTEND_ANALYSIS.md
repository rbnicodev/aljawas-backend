# Frontend Analysis - Aljawas Web App

**URL**: https://aljawas-a3504.web.app  
**Tech Stack**: Astro + React  
**Status**: Fully functional, waiting for backend API integration  
**Date Analyzed**: 2026-11-20

---

## 📱 User Interface Overview

### 1. Main Navigation
- **Logo**: Aljawas (top-left, clickable to return home)
- **Header**: Dark background (#2c3e50 or similar)
- **Layout**: Responsive design

### 2. Home Page (INICIO)

Main menu with 7 primary action buttons:

```
┌─────────────────────────────────────────┐
│          🏠 INICIO (Home Page)          │
├─────────────────────────────────────────┤
│                                         │
│  ┌──────────────────────────────────┐  │
│  │      1. Reservar día             │  │
│  │  (Book a day for dining)         │  │
│  └──────────────────────────────────┘  │
│                                         │
│  ┌──────────────────────────────────┐  │
│  │      2. Calendario reservas      │  │
│  │  (Reservation calendar view)     │  │
│  └──────────────────────────────────┘  │
│                                         │
│  ┌──────────────────────────────────┐  │
│  │      3. Tablón                   │  │
│  │  (Bulletin board - news)         │  │
│  └──────────────────────────────────┘  │
│                                         │
│  ┌──────────────────────────────────┐  │
│  │      4. Reservar Mesa M&C        │  │
│  │  (Reserve table at M&C)          │  │
│  └──────────────────────────────────┘  │
│                                         │
│  ┌──────────────────────────────────┐  │
│  │      5. Resumen Mesas M&C        │  │
│  │  (Table summary/status)          │  │
│  └──────────────────────────────────┘  │
│                                         │
│  ┌──────────────────────────────────┐  │
│  │      6. Menús de M&C             │  │
│  │  (View available menus)          │  │
│  └──────────────────────────────────┘  │
│                                         │
│  ┌──────────────────────────────────┐  │
│  │      7. Pagos                    │  │
│  │  (Payment system)                │  │
│  └──────────────────────────────────┘  │
│                                         │
└─────────────────────────────────────────┘
```

---

## 🗂️ Modules & Routes

### Module 1: Reservar Día (Book a Day)

**Route**: `/day_user_selection`

**Current State**: 
- Shows loading state: "Cargando usuarios..."
- Dropdown selector: "-- Selecciona --"
- Buttons: "Cancelar", "Entrar"

**Components**:
- User selector dropdown
- Form submission buttons

**Required API**: 
- `GET /api/users` - Populate dropdown with users

**Next Steps**:
- After selecting user, should show date/time picker
- Submit creates a day reservation

### Module 2: Calendario Reservas (Reservation Calendar)

**Route**: `/calendar`

**Purpose**: View all reservations in a calendar format

**Components**:
- Calendar view (likely using a library like FullCalendar)
- Reservation indicators
- Possibly date filtering

**Required API**: 
- `GET /api/reservations` - Get all reservations for calendar

### Module 3: Tablón (Bulletin Board)

**Route**: `/bulletin_board` (presumed)

**Purpose**: Display news, announcements, and important information

**Features** (presumed):
- List of news items
- Date published
- Author information
- Admin ability to create/edit news

**Required APIs**:
- `GET /api/news` - List all news
- `POST /api/news` - Create news (admin)
- `PUT /api/news/{id}` - Edit news (admin)
- `DELETE /api/news/{id}` - Delete news (admin)

### Module 4: Reservar Mesa M&C (Reserve Table)

**Route**: `/table_reservation` or `/day_user_selection?module=table`

**Purpose**: Make table reservations at M&C

**Components**:
- Turno picker (jueves cena, viernes comida… del programa activo)
- Selector de comensales adultos, niños y plato principal por comensal (entrante/postre opcionales)
- Resumen del precio (calculado por el backend)

**Required APIs**:
- `GET /api/mesas/programas/{id}/turnos` - Turnos disponibles
- `GET /api/mesas/turnos/{id}/menu` - Menú del turno (precios y oferta de platos por tipo)
- `GET /api/mesas/turnos/{id}/disponibilidad` - Aforo libre
- `POST /api/mesas/turnos/{id}/reservas` - Crear reserva
- `PUT /api/mesas/reservas/{id}` / `DELETE /api/mesas/reservas/{id}` - Editar / cancelar

### Module 5: Resumen Mesas M&C (Table Summary)

**Route**: `/summary_tables`

**Purpose**: Dashboard showing table status and reservations

**Features** (presumed):
- Aforo por turno (adultos y niños)
- Reservas de un turno

**Required API**:
- `GET /api/mesas/turnos/{id}/disponibilidad` - Aforo del turno
- `GET /api/mesas/turnos/{id}/reservas` - Reservas del turno (gestores)

### Module 6: Menús de M&C (Menus)

**Route**: `/menus`

**Purpose**: View available menus and menu items

**Components**:
- Menu list
- Menu items and descriptions
- Possibly prices and availability

**Required APIs**:
- `GET /api/menus` - List all menus
- `GET /api/menus/{id}` - Get menu details

### Module 7: Pagos (Payments)

**Route**: `/payments`

**Purpose**: Payment management, billing, balance tracking

**Components** (presumed):
- Balance display
- Payment history
- Payment method selection
- Invoice/receipt view

**Required APIs**:
- `GET /api/users/{id}/balance` - Get user balance
- `GET /api/payments` - Get payment history
- `POST /api/payments` - Register payment
- `GET /api/payments/balance-summary` - Balance summary

---

## 🔌 API Contracts

### Standard Response Format

All APIs should return:

```typescript
interface ApiResponse<T> {
  success: boolean;
  data?: T;
  error?: string;
  message?: string;
  timestamp?: string;
}

interface ListResponse<T> extends ApiResponse<T[]> {
  pagination?: {
    total: number;
    page: number;
    pageSize: number;
    hasMore: boolean;
  };
}
```

### Authentication

All APIs should:
- Accept `Authorization: Bearer {JWT_TOKEN}` header
- Return 401 Unauthorized if token is missing or invalid
- Return 403 Forbidden if user lacks required roles

### Error Handling

Standard error responses:

```json
{
  "success": false,
  "error": "UNAUTHORIZED",
  "message": "No autenticado. Por favor inicia sesión"
}
```

```json
{
  "success": false,
  "error": "FORBIDDEN",
  "message": "No tienes permisos para acceder a este recurso"
}
```

---

## 🚀 Integration Roadmap

### Phase 1.5: Backend API Development (CURRENT)

**Timeline**: 2-3 weeks estimated

**Deliverables**:
1. ✅ Analyze frontend structure (DONE)
2. ⏳ Implement 6 core API modules
3. ⏳ Database schema for all entities
4. ⏳ Flyway migrations
5. ⏳ 50+ integration tests
6. ⏳ API documentation

**Success Criteria**:
- All 25+ APIs implemented and tested
- Frontend pages no longer show "Cargando..."
- Full CRUD operations working
- All validation in place

### Phase 2: RBAC & Authorization

**Timeline**: 1-2 weeks

**Prerequisites**: Phase 1.5 complete

**Features**:
- Role-based access control
- User profile management
- Permission enforcement
- Audit logging

### Phase 3: Advanced Features

**Future Enhancements**:
- Real-time updates (WebSocket)
- Advanced filtering and search
- Export to PDF/Excel
- Mobile optimization
- Offline capability

---

## 🎯 Next Steps for Development

1. **Create Users Module REST API**
   - GET /api/users
   - GET /api/users/{id}
   - POST /api/users (OAuth callback integration)

2. **Create Reservations Module REST API**
   - GET /api/reservations
   - POST /api/reservations
   - PUT/DELETE operations

3. **Create News/Bulletin Module**
   - Full CRUD for news items

4. **Create Tables Module**
   - Full CRUD for table management

5. **Create Menus Module**
   - Full CRUD for menus and items

6. **Create Payments Module**
   - Payment tracking and balance management

7. **Integration Testing**
   - Test all modules with frontend
   - Performance testing
   - Security testing

---

## ✅ Verification Checklist

Before considering Phase 1.5 complete:

- [ ] All users dropdown loads correctly
- [ ] Calendar shows reservations
- [ ] News items display on bulletin board
- [ ] Tables show availability
- [ ] Menus display items
- [ ] Payment history shows
- [ ] All forms submit without errors
- [ ] Authentication/authorization working
- [ ] Error messages are user-friendly
- [ ] Performance is acceptable

---

**Last Updated**: 2026-11-20  
**Analysis By**: Copilot AI  
**Status**: Complete - Ready for backend implementation
