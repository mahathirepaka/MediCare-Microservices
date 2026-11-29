MediCare updated frontend

Folder contents:
- index.html: sign-in / registration page
- app.html: updated patient dashboard
- css/style.css: corrected stylesheet filename and CSS
- js/api.js: existing API Gateway endpoints and authentication/session handling
- js/app.js: existing booking, doctors, appointments, billing and service UI logic with updated navigation/profile support

Install:
1. Stop Live Server.
2. Rename your current frontend folder to frontend-backup.
3. Extract this ZIP.
4. Place the extracted frontend folder beside your backend service folders.
5. Open frontend/index.html with VS Code Live Server.
6. Keep the backend services and API Gateway running.

The API client still uses http://localhost:8080 as the API Gateway.
Frontend menu hiding is a user-interface feature; backend authorization must remain enabled.
