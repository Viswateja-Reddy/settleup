import { zodResolver } from '@hookform/resolvers/zod';
import { Loader2, X } from 'lucide-react';
import { useForm } from 'react-hook-form';
import { toast } from 'sonner';
import { z } from 'zod';
import { groupService } from '../../services/groupService';
import type { GroupResponse } from '../../types';
import { getErrorMessage } from '../../utils/format';
import { FormField } from '../common/FormField';

const createGroupSchema = z.object({
  name: z
    .string()
    .trim()
    .min(2, 'Group name must be at least 2 characters')
    .max(100, 'Group name must be at most 100 characters'),
  description: z.string().trim().max(255, 'Description must be at most 255 characters').optional(),
});

type CreateGroupFormValues = z.infer<typeof createGroupSchema>;

interface CreateGroupModalProps {
  open: boolean;
  onClose: () => void;
  onCreated: (group: GroupResponse) => void;
}

export function CreateGroupModal({ open, onClose, onCreated }: CreateGroupModalProps) {
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<CreateGroupFormValues>({
    resolver: zodResolver(createGroupSchema),
    defaultValues: { name: '', description: '' },
  });

  if (!open) return null;

  const onSubmit = async (values: CreateGroupFormValues) => {
    try {
      const created = await groupService.createGroup({
        name: values.name,
        description: values.description || undefined,
      });
      toast.success(`Group "${created.name}" created!`);
      reset();
      onCreated(created);
      onClose();
    } catch (err) {
      toast.error(getErrorMessage(err, 'Failed to create group'));
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4 backdrop-blur-[1px]">
      <div className="w-full max-w-md rounded-xl border border-[#E2E8F0] bg-white p-6 shadow-xl">
        <div className="flex items-center justify-between border-b border-[#E2E8F0] pb-4">
          <div>
            <h3 className="text-base font-semibold text-[#0F172A]">Create a new group</h3>
            <p className="text-xs text-[#64748B]">Start splitting shared expenses with friends.</p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close modal"
            className="rounded-lg p-1.5 text-[#64748B] hover:bg-slate-100 hover:text-[#0F172A]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit(onSubmit)} className="mt-5 space-y-4">
          <FormField label="Group name" htmlFor="group-name" error={errors.name?.message} required>
            <input
              id="group-name"
              type="text"
              placeholder="e.g., Goa Trip, Flatmates"
              {...register('name')}
              className="h-10 w-full rounded-lg border border-[#E2E8F0] bg-white px-3 text-sm text-[#0F172A] placeholder:text-[#64748B] focus:border-[#059669] focus:outline-none focus:ring-2 focus:ring-[#059669]/20"
            />
          </FormField>

          <FormField
            label="Description"
            htmlFor="group-description"
            error={errors.description?.message}
            hint="Optional short note about this group"
          >
            <textarea
              id="group-description"
              rows={3}
              placeholder="Weekend trip expenses, shared rent, etc."
              {...register('description')}
              className="w-full rounded-lg border border-[#E2E8F0] bg-white px-3 py-2 text-sm text-[#0F172A] placeholder:text-[#64748B] focus:border-[#059669] focus:outline-none focus:ring-2 focus:ring-[#059669]/20"
            />
          </FormField>

          <div className="flex justify-end gap-3 pt-2">
            <button
              type="button"
              onClick={onClose}
              disabled={isSubmitting}
              className="rounded-lg border border-[#E2E8F0] bg-white px-4 py-2 text-sm font-medium text-[#0F172A] hover:bg-slate-50 disabled:opacity-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSubmitting}
              className="inline-flex items-center gap-2 rounded-lg bg-[#059669] px-4 py-2 text-sm font-medium text-white hover:bg-[#047857] disabled:opacity-60"
            >
              {isSubmitting && <Loader2 className="h-4 w-4 animate-spin" />}
              Create Group
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
