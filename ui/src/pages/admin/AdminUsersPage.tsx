import { useEffect, useState } from "react";
import { apiCall } from "../../api/client";
import type { UserRecord } from "../../api/types";

/** Admin — usuários (task 04): GET /admin/users (RPC ListUsers da task 01). */
export function AdminUsersPage() {
  const [users, setUsers] = useState<UserRecord[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    apiCall<UserRecord[]>("GET", "/admin/users")
      .then(setUsers)
      .catch((err) => setError(err instanceof Error ? err.message : String(err)));
  }, []);

  if (error) {
    return (
      <main className="page">
        <h1>Admin — Usuários</h1>
        <p className="error">{error}</p>
      </main>
    );
  }

  return (
    <main className="page">
      <h1>Admin — Usuários</h1>
      {users === null ? (
        <p>Carregando...</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>id</th>
              <th>Email</th>
              <th>Role</th>
            </tr>
          </thead>
          <tbody>
            {users.map((user) => (
              <tr key={user.id}>
                <td>{user.id}</td>
                <td>{user.email}</td>
                <td>{user.role}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </main>
  );
}