import { fetchIsAppAdmin, IS_APP_ADMIN_QUERY_KEY } from "@/lib/changelog";
import { Button } from "@curolia/ui/button";
import {
  Field,
  FieldDescription,
  FieldLabel,
  FormActions,
  FormSection,
} from "@curolia/ui/form-layout";
import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";

/** The way to the reports, for admins only. */
export function ReportsLinkSection() {
  const adminQuery = useQuery({
    queryKey: IS_APP_ADMIN_QUERY_KEY,
    queryFn: fetchIsAppAdmin,
  });
  if (!adminQuery.data) return null;
  return (
    <FormSection>
      <Field>
        <FieldLabel>Reports</FieldLabel>
        <FieldDescription>
          Profiles, maps, pins and comments that people reported. Only admins
          see this.
        </FieldDescription>
      </Field>
      <FormActions>
        <Button variant="outline" render={<Link to="/reports" />}>
          Open reports
        </Button>
      </FormActions>
    </FormSection>
  );
}
